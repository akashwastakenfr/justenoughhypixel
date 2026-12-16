#!/data/data/com.termux/files/usr/bin/bash
# Shows JustEnoughHypixel process/port status on Termux.
set -uo pipefail
ROOT="${ASCENT_RUNTIME:-$HOME/AscentRuntime}"
DATA="$ROOT/data"
port_open() { (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null && exec 3>&-; }
pid_of() { [ -f "$DATA/$1.pid" ] && cat "$DATA/$1.pid" 2>/dev/null || true; }

echo ""
echo "JustEnoughHypixel status (runtime: $ROOT)"
for row in \
    "redis:Redis:6379" \
    "proxy:Velocity proxy:25565" \
    "lobby:Lobby:25567" \
    "skyblock:SkyBlock Hub:25566" \
    "island:SkyBlock Island:25568" \
    "dungeon-hub:Dungeon Hub:25569" \
    "dungeon:Dungeon:25570"; do
    name="${row%%:*}"; rest="${row#*:}"; label="${rest%%:*}"; port="${rest#*:}"
    pid="$(pid_of "$name")"
    alive=0
    if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then alive=1; fi
    if port_open "$port"; then alive=1; fi
    if [ "$alive" -eq 1 ]; then state="RUNNING"; else state="stopped"; fi
    if port_open "$port"; then pstate="port $port open"; else pstate="port $port closed"; fi
    printf "  %-18s %-8s %-16s pid=%s\n" "$label" "$state" "$pstate" "${pid:--}"
done
free -m 2>/dev/null | head -n 2
