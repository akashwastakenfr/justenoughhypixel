#!/data/data/com.termux/files/usr/bin/bash
# Starts the full JustEnoughHypixel stack on Termux (phone/Android).
# Order: Redis -> Velocity proxy -> Lobby/Hub/Island/Dungeon Hub/Dungeon.
# Re-running skips processes that are already running.
set -uo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="${ASCENT_RUNTIME:-$HOME/AscentRuntime}"
DATA="$ROOT/data"
LOGS="$ROOT/logs"
mkdir -p "$DATA" "$LOGS"

PROXY_HEAP=${PROXY_HEAP:-256}
LOBBY_HEAP=${LOBBY_HEAP:-256}
HUB_HEAP=${HUB_HEAP:-576}
ISLAND_HEAP=${ISLAND_HEAP:-1024}
DUNGEON_HUB_HEAP=${DUNGEON_HUB_HEAP:-320}
DUNGEON_HEAP=${DUNGEON_HEAP:-640}
JAVA_BIN="${JAVA_BIN:-java}"

port_open() { (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null && exec 3>&-; }
pid_of() { [ -f "$DATA/$1.pid" ] && cat "$DATA/$1.pid" 2>/dev/null || true; }
pid_alive() { local p; p="$(pid_of "$1")"; [ -n "$p" ] && kill -0 "$p" 2>/dev/null; }

wait_port() {
    local port="$1" timeout="$2" pid="${3:-}" end
    end=$(( $(date +%s) + timeout ))
    while [ "$(date +%s)" -lt "$end" ]; do
        port_open "$port" && return 0
        if [ -n "$pid" ] && ! kill -0 "$pid" 2>/dev/null; then return 1; fi
        sleep 0.5
    done
    port_open "$port"
}

fail() { echo "ERROR: $*" >&2; exit 1; }

[ -f "$ROOT/velocity.jar" ] || fail "missing $ROOT/velocity.jar"
[ -f "$ROOT/jars/JustEnoughHypixelServer.jar" ] || fail "missing $ROOT/jars/JustEnoughHypixelServer.jar"
command -v "$JAVA_BIN" >/dev/null 2>&1 || fail "java not found"
command -v proot-distro >/dev/null 2>&1 || fail "proot-distro not found"
if command -v termux-wake-lock >/dev/null 2>&1; then termux-wake-lock; fi

echo "Using $("$JAVA_BIN" -version 2>&1 | head -n 1)"

# Shared Velocity forwarding secret (generated once).
if [ ! -s "$ROOT/forwarding.secret" ]; then
    ( cd "$ROOT" && od -An -N24 -tx1 /dev/urandom | tr -d ' \n' > forwarding.secret )
    echo "Generated forwarding.secret"
fi
export SQLITE_PATH="$ROOT/data/justenoughhypixel.db"
export REDIS_HOST=127.0.0.1
export REDIS_PORT=6379

# ---- 1. Redis (ephemeral only) ----
echo "[1/4] Redis"
if port_open 6379; then
    echo "  already listening on 6379"
else
    ( cd "$DATA" && nohup redis-server --bind 127.0.0.1 --port 6379 --protected-mode yes \
        --maxmemory 32mb --maxmemory-policy allkeys-lru --save "" --appendonly no \
        --dir "$DATA" --logfile "$LOGS/redis.log" --daemonize no \
        > "$LOGS/redis.out.log" 2>&1 < /dev/null & echo $! > "$DATA/redis.pid" )
    wait_port 6379 20 "$(pid_of redis)" || fail "redis failed to start - see $LOGS/redis.log"
    echo "  up (pid $(pid_of redis))"
fi

# ---- 2. Velocity proxy ----
echo "[2/4] Velocity proxy"
if port_open 25565; then
    echo "  already listening on 25565"
else
    ( cd "$ROOT" && nohup "$JAVA_BIN" -Xms32m -Xmx${PROXY_HEAP}m -XX:+UseSerialGC -XX:-UsePerfData \
        -XX:+ExitOnOutOfMemoryError -Dfile.encoding=UTF-8 -Duser.timezone=UTC -Djava.net.preferIPv4Stack=true \
        --enable-native-access=ALL-UNNAMED -jar velocity.jar \
        > "$LOGS/proxy.log" 2>&1 < /dev/null & echo $! > "$DATA/proxy.pid" )
    wait_port 25565 120 "$(pid_of proxy)" || fail "Velocity failed to open 25565 - see $LOGS/proxy.log"
    echo "  up (pid $(pid_of proxy))"
fi

# ---- 3. Backend roles (inside proot Ubuntu + Linux JDK 25) ----
start_role() {
    local name="$1" role="$2" type="$3" port="$4" heap="$5"
    local broadcast_name="$name"
    case "$name" in
        lobby) broadcast_name="lobby-1" ;;
        skyblock) broadcast_name="hub-1" ;;
        island) broadcast_name="sbi-1" ;;
        dungeon-hub) broadcast_name="dh-1" ;;
        dungeon) broadcast_name="dg-1" ;;
    esac
    if pid_alive "$name"; then
        echo "  $name already running (pid $(pid_of "$name"))"
        return 0
    fi
    if port_open "$port"; then
        echo "  $name port $port already open"
        return 0
    fi
    ( cd "$ROOT" && ASCENT_RUNTIME="$ROOT" JAVA_BIN="$HOME/tools/jdk25/bin/java" \
        nohup proot-distro login ubuntu -- bash "$SCRIPT_DIR/run-game-inside.sh" \
        "$role" "$heap" "$broadcast_name" "$type" "$port" \
        > "$LOGS/$name.log" 2>&1 < /dev/null & echo $! > "$DATA/$name.pid" )
    echo "  starting $name on $port (heap ${heap}m, pid $(pid_of "$name"))"
}

echo "[3/4] Backends"
start_role lobby lobby HUB 25567 "$LOBBY_HEAP"
start_role skyblock hub HUB 25566 "$HUB_HEAP"
start_role island island ISLAND 25568 "$ISLAND_HEAP"
start_role dungeon-hub dungeon-hub DUNGEON_HUB 25569 "$DUNGEON_HUB_HEAP"
start_role dungeon dungeon DUNGEON 25570 "$DUNGEON_HEAP"

# ---- 4. Wait for readiness ----
echo "[4/4] Waiting for backend ports..."
for entry in "lobby:25567:Lobby" "skyblock:25566:SkyBlock Hub" "island:25568:SkyBlock Island" "dungeon-hub:25569:Dungeon Hub" "dungeon:25570:Dungeon"; do
    name="${entry%%:*}"
    rest="${entry#*:}"
    port="${rest%%:*}"
    label="${rest#*:}"
    if wait_port "$port" 180 "$(pid_of "$name")"; then
        echo "  $label: port $port ready"
    else
        echo "  $label did NOT open port $port. Last log lines:"
        tail -n 12 "$LOGS/$name.log" 2>/dev/null | sed 's/^/    /'
        fail "$label failed to start - see $LOGS/$name.log"
    fi
done

echo ""
echo "JustEnoughHypixel is up. Connect to <phone-ip>:25565 (offline mode)."
echo "Tailscale: use the phone's Tailscale IP or MagicDNS name."
