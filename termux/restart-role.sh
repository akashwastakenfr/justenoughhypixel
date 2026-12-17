#!/data/data/com.termux/files/usr/bin/bash
# Fast single-role restart for iteration (e.g. "restart-role.sh dungeon").
# Stops only the requested role, then calls start.sh which skips everything
# that is still running and brings the stopped role back up.
set -uo pipefail

ROLE="${1:-dungeon}"
ROOT="${ASCENT_RUNTIME:-$HOME/AscentRuntime}"
DATA="$ROOT/data"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PIDFILE="$DATA/$ROLE.pid"

echo "Restarting role: $ROLE"
if [ -f "$PIDFILE" ]; then
    pid="$(cat "$PIDFILE" 2>/dev/null || true)"
    if [ -n "$pid" ]; then
        # Kill children first, then the proot wrapper.
        pkill -TERM -P "$pid" 2>/dev/null || true
        kill "$pid" 2>/dev/null || true
        sleep 1
        pkill -KILL -P "$pid" 2>/dev/null || true
        kill -9 "$pid" 2>/dev/null || true
    fi
    rm -f "$PIDFILE"
fi

# Catch any process that escaped the wrapper for this specific role.
pkill -f "run-game-inside.sh $ROLE " 2>/dev/null || true
pkill -f "fun.ascent.server.Bootstrap $ROLE" 2>/dev/null || true
sleep 1

exec bash "$SCRIPT_DIR/start.sh"
