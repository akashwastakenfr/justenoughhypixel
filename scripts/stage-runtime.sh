#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/dist/justenoughhypixel"
rm -rf "$OUT"
mkdir -p "$OUT/jars" "$OUT/plugins" "$OUT/scripts" "$OUT/configuration" "$OUT/skyblock.dungeon"

copy() {
  local src="$1" dst="$2"
  if [ ! -e "$src" ]; then
    echo "Missing runtime input: $src" >&2
    exit 1
  fi
  cp -r "$src" "$dst"
}

# Built server jars (all produced by `./gradlew build`)
for jar in \
  core-lobby/build/libs/CoreLobby.jar \
  core-skyblock/build/libs/CoreSkyblock.jar \
  core-proxy/build/libs/CoreProxy.jar \
  discord-sync/build/libs/DiscordSync.jar \
  loader/build/libs/AscentLoader.jar \
  service.friend/build/libs/FriendService.jar \
  service.party/build/libs/PartyService.jar \
  skyblock.dungeon/build/libs/SkyblockDungeon.jar \
  skyblock.dungeon_hub/build/libs/DungeonHub.jar \
  skyblock.hub/build/libs/SkyblockHub.jar \
  skyblock.island/build/libs/SkyblockIsland.jar
do
  copy "$ROOT/$jar" "$OUT/jars/"
done

# Proxy runtime (Velocity runs from the runtime root)
copy "$ROOT/proxy/velocity-3.5.0-SNAPSHOT-593.jar" "$OUT/velocity.jar"
copy "$ROOT/proxy/velocity.toml" "$OUT/velocity.toml"
copy "$ROOT/proxy/lang" "$OUT/lang"
cp "$ROOT/core-proxy/build/libs/CoreProxy.jar" "$OUT/plugins/CoreProxy.jar"
cp "$ROOT/discord-sync/build/libs/DiscordSync.jar" "$OUT/plugins/DiscordSync.jar"

# Game assets and data-driven content (kept intact)
copy "$ROOT/maps" "$OUT/maps"
copy "$ROOT/configuration/." "$OUT/configuration/"
copy "$ROOT/skyblock.dungeon/akyblockResources" "$OUT/skyblock.dungeon/akyblockResources"

# Config templates and helper scripts
cp "$ROOT/global_config.example.json" "$OUT/global_config.example.json"
cp "$ROOT"/scripts/*.ps1 "$OUT/scripts/" 2>/dev/null || true

cat > "$OUT/README.txt" <<'EOF'
JustEnoughHypixel runtime bundle
================================
Built automatically on GitHub Actions. Nothing needs to be compiled locally.

1. Copy global_config.example.json to global_config.json and adjust paths if needed.
2. Start a local Redis-compatible server on 127.0.0.1:6379 (ephemeral only).
3. Run scripts/start-all.ps1 from this folder (PowerShell).
   The script generates proxy/forwarding.secret on first run.
4. Connect with Minecraft Java 1.21.11 to localhost:25565.

Environment variables:
  SQLITE_PATH   SQLite database file (default: data/justenoughhypixel.db)
  REDIS_HOST    default 127.0.0.1
  REDIS_PORT    default 6379

Discord bot (optional):
  Run jeh-discord-bot.exe with DISCORD_TOKEN, GUILD_ID, LINK_CHANNEL_ID,
  ADMIN_ROLE_IDS and SQLITE_PATH pointing at the same database file.
EOF

cd "$ROOT/dist"
if [ -f "$ROOT/discord-bot/target/release/jeh-discord-bot.exe" ]; then
  cp "$ROOT/discord-bot/target/release/jeh-discord-bot.exe" "$OUT/"
fi
rm -f justenoughhypixel-runtime.zip
zip -qr justenoughhypixel-runtime.zip justenoughhypixel
echo "Runtime bundle: $ROOT/dist/justenoughhypixel-runtime.zip ($(du -h "$ROOT/dist/justenoughhypixel-runtime.zip" | cut -f1))"
