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

# One shared server classpath for all Minestom roles (hub, island, dungeon,
# dungeon hub, lobby). Dependencies are shipped once instead of once per role.
copy "$ROOT/server/build/libs/JustEnoughHypixelServer.jar" "$OUT/jars/"

# Proxy runtime (Velocity runs from the runtime root)
copy "$ROOT/proxy/velocity-3.5.0-SNAPSHOT-593.jar" "$OUT/velocity.jar"
copy "$ROOT/proxy/velocity.toml" "$OUT/velocity.toml"
copy "$ROOT/proxy/lang" "$OUT/lang"
# One merged plugin jar: CoreProxy + DiscordSync commands + embedded social services.
cp "$ROOT/core-proxy/build/libs/CoreProxy.jar" "$OUT/plugins/CoreProxy.jar"
# ViaVersion: our backends speak 1.21.11 (protocol 774), no backend auto-ping needed.
mkdir -p "$OUT/plugins/viaversion"
cp "$ROOT/proxy/viaversion-config.yml" "$OUT/plugins/viaversion/config.yml"

# Game assets and data-driven content (kept intact; the archive handles compression)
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

1. Copy global_config.example.json to global_config.json if you want custom paths.
2. Start a local Redis-compatible server on 127.0.0.1:6379 (ephemeral only).
3. Run scripts/start-all.ps1 from this folder (PowerShell).
   The script generates forwarding.secret on first run.
4. Connect with Minecraft Java 1.21.11 to localhost:25565.

Environment variables:
  SQLITE_PATH   SQLite database file (default: data/justenoughhypixel.db)
  REDIS_HOST    default 127.0.0.1
  REDIS_PORT    default 6379

Discord bot (optional):
  Run jeh-discord-bot.exe with DISCORD_TOKEN, GUILD_ID, LINK_CHANNEL_ID,
  ADMIN_ROLE_IDS and SQLITE_PATH pointing at the same database file.
EOF

echo "Staged runtime directory: $OUT ($(du -sh "$OUT" | cut -f1) raw)"
