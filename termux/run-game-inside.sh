#!/bin/bash
# Runs one JustEnoughHypixel backend role inside the Ubuntu proot rootfs.
# Native Polar/zstd-jni libraries need glibc; Android bionic cannot load them.
ROLE="$1"
HEAP="${2:-512}"
NAME="${3:-$ROLE}"
TYPE="${4:-HUB}"
PORT="${5:-25566}"

ROOT="${ASCENT_RUNTIME:-/data/data/com.termux/files/home/AscentRuntime}"
JAVA="${JAVA_BIN:-/data/data/com.termux/files/home/tools/jdk25/bin/java}"

cd "$ROOT" || exit 1

export SQLITE_PATH="$ROOT/data/justenoughhypixel.db"
export REDIS_HOST=127.0.0.1
export REDIS_PORT=6379
export ASCENT_SERVER_NAME="$NAME"
export ASCENT_ADVERTISE_HOST=127.0.0.1
export ASCENT_SERVER_PORT="$PORT"
if [ "$ROLE" != "lobby" ]; then
    export ASCENT_SERVER_TYPE="$TYPE"
fi

exec "$JAVA" \
    -Xms64m -Xmx${HEAP}m -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError \
    -Dfile.encoding=UTF-8 -Duser.timezone=UTC -Djava.net.preferIPv4Stack=true \
    --enable-native-access=ALL-UNNAMED \
    -cp "jars/JustEnoughHypixelServer.jar" fun.ascent.server.Bootstrap "$ROLE"
