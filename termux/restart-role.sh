#!/data/data/com.termux/files/usr/bin/bash
# Fast single-role restart for iteration (e.g. "restart-role.sh dungeon").
# Stops only the requested role, waits for its port to close, then calls
# start.sh which skips everything that is still running and brings the
# stopped role back up.
set -uo pipefail

ROLE="${1:-dungeon}"
ROOT="${ASCENT_RUNTIME:-$HOME/AscentRuntime}"
DATA="$ROOT/data"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# PID files are named after the start.sh entry, launch roles may differ (hub).
case "$ROLE" in
    hub) PIDNAME="skyblock" ;;
    *) PIDNAME="$ROLE" ;;
esac
case "$ROLE" in
    proxy) PORT=25565 ;;
    skyblock|hub) PORT=25566 ;;
    lobby) PORT=25567 ;;
    island) PORT=25568 ;;
    dungeon-hub) PORT=25569 ;;
    dungeon) PORT=25570 ;;
    redis) PORT=6379 ;;
    *) PORT="" ;;
esac
PIDFILE="$DATA/$PIDNAME.pid"
port_open() { [ -n "$PORT" ] && (exec 3<>"/dev/tcp/127.0.0.1/$PORT") 2>/dev/null; }

echo "Restarting role: $ROLE"
if [ -f "$PIDFILE" ]; then
    pid="$(cat "$PIDFILE" 2>/dev/null || true)"
    if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
        # Kill children first, then the proot wrapper.
        pkill -TERM -P "$pid" 2>/dev/null || true
        kill -TERM "$pid" 2>/dev/null || true
        # Short grace period (max 1s) instead of a fixed sleep.
        for _ in 1 2 3 4 5 6 7 8 9 10; do
            kill -0 "$pid" 2>/dev/null || break
            sleep 0.1
        done
        pkill -KILL -P "$pid" 2>/dev/null || true
        kill -9 "$pid" 2>/dev/null || true
    fi
    rm -f "$PIDFILE"
fi

# Catch any process that escaped the wrapper for this specific role.
pkill -f "run-game-inside.sh $ROLE " 2>/dev/null || true
pkill -f "fun.ascent.server.Bootstrap $ROLE" 2>/dev/null || true

# Wait for the port to be released so start.sh does not treat the old
# process as still running. Usually released immediately.
if [ -n "$PORT" ]; then
    for _ in $(seq 1 30); do
        port_open || break
        sleep 0.1
    done
fi

exec bash "$SCRIPT_DIR/start.sh"
