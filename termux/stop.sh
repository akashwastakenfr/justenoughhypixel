#!/data/data/com.termux/files/usr/bin/bash
# Stops everything started by termux/start.sh.
set -uo pipefail
ROOT="${ASCENT_RUNTIME:-$HOME/AscentRuntime}"
DATA="$ROOT/data"

echo "Stopping JustEnoughHypixel..."
# Signal all recorded processes first (parallel) instead of sleeping per role.
pids=""
for name in lobby skyblock island dungeon-hub dungeon proxy redis; do
    if [ -f "$DATA/$name.pid" ]; then
        pid="$(cat "$DATA/$name.pid" 2>/dev/null || true)"
        if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
            kill "$pid" 2>/dev/null || true
            pids="$pids $pid"
            echo "  stopping $name (pid $pid)"
        fi
        rm -f "$DATA/$name.pid"
    fi
done

# Give processes up to 0.6s to exit, then force kill whatever is left.
alive=""
if [ -n "$pids" ]; then
    for _ in 1 2 3 4 5 6; do
        alive=""
        for pid in $pids; do
            kill -0 "$pid" 2>/dev/null && alive="$alive $pid"
        done
        [ -z "$alive" ] && break
        sleep 0.1
    done
    for pid in $alive; do
        kill -9 "$pid" 2>/dev/null || true
    done
fi

# Catch children that escaped the wrappers / stale pid files.
pkill -f "fun.ascent.server.Bootstrap" 2>/dev/null || true
pkill -f "velocity.jar" 2>/dev/null || true
pkill -f "redis-server 127.0.0.1:6379" 2>/dev/null || true

# Wait (bounded to 3s) for the known ports to close so an immediate start.sh
# does not skip roles that are still shutting down.
ports_closed() {
    for p in 6379 25565 25567 25566 25568 25569 25570; do
        (exec 3<>"/dev/tcp/127.0.0.1/$p") 2>/dev/null && return 1
    done
    return 0
}
for _ in $(seq 1 30); do
    ports_closed && break
    sleep 0.1
done

echo "Everything stopped."
