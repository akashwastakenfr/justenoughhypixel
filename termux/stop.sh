#!/data/data/com.termux/files/usr/bin/bash
# Stops everything started by termux/start.sh.
set -uo pipefail
ROOT="${ASCENT_RUNTIME:-$HOME/AscentRuntime}"
DATA="$ROOT/data"

stop_named() {
    local name="$1" pid
    if [ -f "$DATA/$name.pid" ]; then
        pid="$(cat "$DATA/$name.pid" 2>/dev/null || true)"
        if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
            kill "$pid" 2>/dev/null || true
            sleep 0.3
            kill -9 "$pid" 2>/dev/null || true
            echo "  stopped $name (pid $pid)"
        fi
        rm -f "$DATA/$name.pid"
    fi
}

echo "Stopping JustEnoughHypixel..."
for name in lobby skyblock island dungeon-hub dungeon proxy redis; do
    stop_named "$name"
done
pkill -f "fun.ascent.server.Bootstrap" 2>/dev/null || true
pkill -f "velocity.jar" 2>/dev/null || true
pkill -f "redis-server 127.0.0.1:6379" 2>/dev/null || true
echo "Everything stopped."
