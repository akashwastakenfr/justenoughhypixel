# JustEnoughHypixel

A 1:1 Hypixel SkyBlock reimplementation for Minestom, rebuilt to run well on modest hardware without cutting features or content.

JustEnoughHypixel started as a fork of [Ascent Skyblock](https://github.com/HajimeOnodera/Ascent) and is being cleaned up, rebuilt, and tuned for low-memory machines (target: an 8 GB laptop with no Docker, MongoDB, or Node.js). Everything in the game stays: all items, recipes, maps, dungeon rooms, NPCs, menus, skills, minions, and the Discord integration.

![JustEnoughHypixel banner](docs/banner.png)

## What's here

- **Hub and lobby** - the full SkyBlock hub with all NPCs, plus the Hypixel-style lobby world and its menus.
- **Player islands** - persistent Polar islands in SQLite, saved asynchronously, loaded per profile, unloaded when vacant.
- **Items, recipes, progression** - the YAML content set (items, 626 recipes, skills, collections, level rewards) loaded into the registry.
- **Minions** - all minion types, storage, upgrades, and persistence.
- **Combat, fishing, quests, HOTM, bestiary, calendar** - all existing gameplay modules and events.
- **Economy** - bazaar, auctions, shops, bank, crafting.
- **Dungeons** - dungeon hub and instanced dungeon rooms (all original `.droom` assets kept).
- **Social** - friends, parties, proxy routing, playtime tracking, ranks, achievements.
- **Discord** - account linking, the verification guide, admin lookup and history commands, nickname sync. The bot is now a small Rust binary (Poise + Serenity) instead of the old Node.js app.

## Stack

| Piece | Choice |
| --- | --- |
| Minecraft server | Java 25 + Minestom 1.21.11 |
| Worlds | Polar (islands and hub worlds) |
| Proxy | Velocity with the CoreProxy plugin |
| Primary storage | SQLite in WAL mode (`sqlite-jdbc`, Extended JSON documents + dedicated tables for islands, worlds and Discord links) |
| Coordination (ephemeral only) | Redis protocol (server pings, pub/sub, save locks, queues) via Jedis; no game data is stored there |
| Discord bot | Rust, `poise` 0.7.1 + `serenity` 0.12.5, `rusqlite` (bundled SQLite) |
| Builds | GitHub Actions (JDK 25 + Cargo). No local Gradle cache needed. |

## Repo layout

| Path | What it is |
| --- | --- |
| `core-skyblock` | Core SkyBlock gameplay (items, skills, minions, profiles, islands, NPCs, events, economy) |
| `skyblock.hub` | SkyBlock hub server (NPCs, world setup) |
| `skyblock.island` | Player island server |
| `skyblock.dungeon`, `skyblock.dungeon_hub` | Dungeon and dungeon hub servers |
| `core-lobby` | Lobby server |
| `core-proxy`, `discord-sync` | Velocity proxy plugin and Discord in-game commands |
| `service.friend`, `service.party` | Friend and party services |
| `commons`, `database` | Shared utilities and the SQLite data layer |
| `loader` | Desktop/CLI launcher for local runs |
| `discord-bot` | Rust Discord bot crate |
| `configuration` | Data-driven item, recipe, skill, collection and bazaar definitions |
| `maps`, `skyblock.dungeon/akyblockResources` | World templates and dungeon room assets |
| `scripts` | Runtime packaging and local Windows launch scripts |
| `docs` | Banner, architecture and feature-parity notes |

## Running locally (no Docker)

Builds happen on GitHub Actions. Your PC only downloads the runtime bundle and runs it with the JDK 25 that is already installed.

1. Open the latest [Nightly release](../../releases/tag/nightly) and download:
   - `justenoughhypixel-runtime.7z` (shared server jar, proxy plugin, assets, configs, launcher)
   - `jeh-discord-bot.exe` (optional Discord bot)
2. Extract the archive somewhere with a few GB free (7-Zip or WinRAR; Windows 11 also opens `.7z` natively).
3. Copy `global_config.example.json` to `global_config.json` if you want to change the SQLite path or Redis port.
4. In PowerShell, from the extracted folder:

```powershell
.\scripts\start-all.ps1
```

On first run a random `forwarding.secret` is generated for Velocity and the backends, and the bundled lightweight Redis-compatible broker (`tools/redis/redis-server.exe`) is started automatically on `127.0.0.1:6379`. It only stores ephemeral pings, locks, pub/sub messages and small queues, so persistence is disabled. Logs go to `logs/`. Stop everything (including the broker) with:

```powershell
.\scripts\start-all.ps1 -Stop
```

Join on `localhost:25565`. The proxy runs in **offline/cracked mode** (`online-mode = false` in `velocity.toml`), so any username works without a Mojang/Microsoft login. Only port 25565 should ever be exposed; backend ports (25566-25570) stay local because they trust Velocity's forwarding secret.

### Supported Minecraft versions

The Minestom backend speaks **1.21.11**, and the bundle ships the official Velocity cross-version plugins so clients on other versions can still connect:

- `ViaVersion` 5.13.0 - lets newer clients connect to the 1.21.11 backend
- `ViaBackwards` 5.13.0 - lets older clients connect (down to 1.9)
- `ViaRewind` 4.2.1 - adds 1.8.x and 1.7.x support on top of ViaBackwards

They live in the runtime `plugins/` folder and are loaded by Velocity automatically. Protocol support is roughly **1.7.10 through the latest release**. Very old clients won't render every 1.21.11 item component or modern UI element perfectly, but they can connect and play. No server-side plugin install is needed; this is not Paper/Spigot, and Bukkit/Spigot plugin jars do not apply.

### Discord bot

The bot shares the same SQLite database as the server. Create a `.env` file next to the executable:

```env
DISCORD_TOKEN=your-bot-token
GUILD_ID=your-guild-id
LINK_CHANNEL_ID=channel-where-/discord-link-works
ADMIN_ROLE_IDS=comma,separated,role,ids
SQLITE_PATH=data/justenoughhypixel.db
```

Then run `jeh-discord-bot.exe`. Slash commands are registered in the configured guild on startup.

## Revamp progress

The server still keeps every original feature and asset. The rewrite is done in phases so the game stays playable between changes:

- [x] Docker removed, prebuilt jars and leaked config removed from the repo
- [x] MongoDB replaced with SQLite (profiles, islands, worlds, Discord links, friend/party data, spawn spots, item cache)
- [x] Node.js Discord bot rewritten in Rust on the same SQLite schema
- [x] GitHub Actions builds both the server runtime bundle and the Windows bot executable
- [x] Runtime slimmed from a 710 MB zip to a shared server jar + merged proxy plugin in an LZMA2 `.7z` (~81 MB before Via/Redis additions)
- [x] Friend/party services embedded in the proxy JVM; proxy plugin merged with DiscordSync
- [x] Local Windows bundle auto-starts a tiny bundled Redis-compatible broker and ships ViaVersion/ViaBackwards/ViaRewind for cross-version clients
- [ ] Group the remaining Minestom roles further for the 8 GB laptop profile (currently leaving them as separate JVMs for stability; next step is merging hub/lobby/dungeon-hub worlds)
- [ ] Memory and tick-time pass: async island saves, lazy world loading, bounded caches, JVM flags and soak tests
- [ ] Full feature-parity test pass and final docs/comment cleanup

## Notes

- Runtime data lives in `data/` and is ignored by git. Never commit `global_config.json`, `.env`, `forwarding.secret`, or `*.db`.
- Java 25 is required by the Gradle toolchain and the runtime. The old README said 21; that was wrong.
- `global_config.json`, the old committed proxy jars, and Docker files from the original repo were intentionally removed.

## Credits

Original project: [Ascent Skyblock](https://github.com/HajimeOnodera/Ascent) by HajimeOnodera and contributors. This revamp keeps the original gameplay content and assets and replaces the infrastructure around it. Hypixel SkyBlock is a game by Hypixel; this is a fan reimplementation.
