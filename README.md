# JustEnoughHypixel

[![Build](https://github.com/akashwastakenfr/justenoughhypixel/actions/workflows/ci.yml/badge.svg)](https://github.com/akashwastakenfr/justenoughhypixel/actions/workflows/ci.yml)
![Java 25](https://img.shields.io/badge/Java-25-orange)
![Minestom 1.21.11](https://img.shields.io/badge/Minestom-1.21.11-blue)
![SQLite](https://img.shields.io/badge/storage-SQLite-003B57)
![Gradle](https://img.shields.io/badge/build-Gradle%20Kotlin%20DSL-02303A)

JustEnoughHypixel is an [Ascent](https://github.com/HajimeOnodera/Ascent)-based Hypixel SkyBlock server fork built on **Minestom 1.21.11**. It runs a complete multi-role stack — Velocity proxy, lobby, SkyBlock hub, player islands, dungeon hub, and dungeon instances — from a single shared server jar, with **SQLite** as the primary datastore and **no Docker, MongoDB, or Node.js** required. The stack is tuned to run on a PC as well as on an Android phone via **Termux + Ubuntu proot**.

![JustEnoughHypixel banner](docs/banner.png)

## Overview

JustEnoughHypixel keeps the Ascent gameplay content set and assets while replacing the surrounding infrastructure with a lighter, single-database runtime:

- **One shared server jar** for every Minestom role, launched per process with its own heap limit.
- **SQLite in WAL mode** for profiles, islands, worlds, Discord links, friends/parties, spawn points, and the item cache.
- **Redis is ephemeral only** — server pings, pub/sub, save locks, and small queues. No game data lives there.
- **Velocity proxy** with offline/cracked join support and merged CoreProxy + DiscordSync + social services in one plugin jar.
- **Rust Discord bot** (`poise` + `serenity` + bundled `rusqlite`) sharing the same SQLite database.
- **Cross-version proxy support** through ViaVersion, ViaBackwards, and ViaRewind.

> This is a fan project and is not affiliated with Hypixel, Mojang, or Microsoft. See [Credits and disclaimer](#credits-and-disclaimer).

## Features

### Gameplay

- **SkyBlock hub** — hub world with 87 hub NPCs, regions, warps, NPC dialogue, and region access rules.
- **Player islands** — persistent Polar islands stored in SQLite, saved asynchronously, loaded per profile, restored with minions/NPCs, and unloaded when vacant.
- **Dungeon hub and Catacombs** — dungeon hub with Mort, Malik, and Ophelia; instanced dungeon generation using the original `.droom` room assets, room clearing, wither/blood doors and keys, dungeon mobs, bosses, ready room, and rewards.
  - Floor-specific work is in progress: the Entrance (Watcher waves + shield) and Floor I (Bonzo balloons + Undead Finale revive) are implemented; later floors and Master Mode variants are planned.
- **Custom items and abilities** — data-driven item definitions from YAML plus explicit Java item behaviors in `ItemCatalog` (swords, shortbows, armor set bonuses, accessories, consumables, tools, reforge modifiers, and more). Items support components, reforge, gemstones, enchantments, and tooltip refresh from definitions.
- **Progression** — skills, collections, skill/collection rewards, SkyBlock levels, HOTM, bestiary, calendar, quests, and playtime tracking.
- **Economy** — bazaar, auctions, bank, shops, crafting, anvil, enchanting, and trading.
- **Minions** — minion types, storage, upgrades, fuel, and persistence.
- **Menus and UI** — inventory GUIs, profile select/create, dungeon floor picker, Ophelia/Malik menus, scoreboard, tab list, action bars, and drop alerts.
- **Combat, fishing, mobs, and loot** — custom mob definitions, loot tables, bestiary tracking, fishing, and related quests.
- **Lobby** — Hypixel-style lobby world with NPCs, menus, leaderboards, scoreboard, achievements, and routing into SkyBlock.
- **Social** — friends and parties through the proxy-embedded services, plus ranks and achievements.

### Platform and deployment

- **Single-jar multi-role backend** — `JustEnoughHypixelServer.jar` with `fun.ascent.server.Bootstrap` selecting the role at launch.
- **Velocity proxy** — CoreProxy handles server registry/routing, friend and party services, and Discord in-game commands. Ships offline mode (`online-mode = false`) so any username can join without a Mojang/Microsoft login.
- **Cross-version clients** — the runtime bundle includes ViaVersion 5.13.0, ViaBackwards 5.13.0, and ViaRewind 4.2.1, giving roughly 1.7.10 through current-release protocol support. Clients on 1.21.11 get the best experience.
- **PC runtime bundle** — GitHub Actions builds a portable `.7z` with the shared jar, proxy, assets, configs, and PowerShell launcher; a bundled lightweight Redis-compatible broker starts automatically with `scripts/start-all.ps1`.
- **Phone/Termux deployment** — scripts in `termux/` start, stop, inspect, and restart individual roles on Android using Ubuntu proot for native Polar/zstd libraries.
- **Discord integration** — Rust bot for account linking, verification guides, admin lookups, link history, and nickname sync; in-game `/discord link`, `/link`, and `/unlink` are handled by the proxy plugin.

## Architecture

```text
                         Minecraft client (Java 1.21.11, ViaVersion for other versions)
                                              |
                                              v
                                  Velocity proxy :25565
                                  CoreProxy.jar (routing, Discord sync,
                                  embedded friend & party services)
                                              |
              +---------------+---------------+---------------+---------------+---------------+
              |               |               |               |               |
              v               v               v               v               v
        Lobby :25567     Hub :25566      Island :25568   Dungeon Hub :25569  Dungeon :25570
        (core-lobby)     (skyblock.hub)  (skyblock.island) (skyblock.dungeon_hub) (skyblock.dungeon)
              |               |               |               |               |
              +---------------+---------------+---------------+---------------+---------------+
                                              |
                              +---------------+---------------+
                              |                               |
                              v                               v
                      SQLite (primary data)          Redis (ephemeral only)
                      data/justenoughhypixel.db      pings, pub/sub, locks, queues
```

All backend roles share one classpath from `jars/JustEnoughHypixelServer.jar` but run in separate JVMs with individual `-Xmx` limits so a heavy island or dungeon process cannot starve the hub or lobby.

### Modules

| Path | Role |
| --- | --- |
| `commons` | Shared utilities, GUI framework, NPC base, Redis/Proxy helpers (`ServerNames`, `ProxyTransfer`), shared dependencies |
| `database` | SQLite data layer (`PlayerRepository`, profile/item/world repositories) using `sqlite-jdbc` and Extended JSON documents |
| `core-skyblock` | Core SkyBlock gameplay: players, items, stats, skills, collections, menus, commands, events, economy, and dungeon APIs |
| `core-lobby` | Main Hypixel-style lobby server |
| `skyblock.hub` | SkyBlock hub server, world setup, and hub NPCs |
| `skyblock.island` | Private player island server with Polar world handling |
| `skyblock.dungeon_hub` | Dungeon hub server with Mort, Malik, and Ophelia |
| `skyblock.dungeon` | Catacombs instance generation, rooms, mobs, bosses, doors/keys, ready room, rewards, and `.droom` assets |
| `core-proxy` | Velocity plugin: routing, server registry, embedded friend/party services, Discord sync; builds `CoreProxy.jar` |
| `service.friend` | Friend service logic (embedded in the proxy JVM for normal runtime) |
| `service.party` | Party service logic (embedded in the proxy JVM for normal runtime) |
| `discord-sync` | In-game Discord link/unlink and account-sync commands, merged into `CoreProxy.jar` |
| `server` | `Bootstrap` role launcher and fat-jar packaging for `JustEnoughHypixelServer.jar` |
| `loader` | Optional desktop/CLI launcher (`AscentLoader.jar`) for local lobby/skyblock/proxy runs; not used by the bundled runtime launcher |
| `proxy` | Bundled Velocity jar, `velocity.toml`, ViaVersion config, and proxy language files |
| `discord-bot` | Rust Discord bot crate (`jeh-discord-bot.exe`), SQLite-backed |
| `configuration` | Data-driven item, recipe, skill, collection, and bazaar definitions under `configuration/skyblock/` |
| `maps` | World templates and hub assets (`sbhub`, `hypixel_lobby.polar`, `privisland.polar`, `dungeon_hub.polar`) |
| `scripts` | Runtime staging, Windows local launcher, and phone dungeon hot-reload scripts |
| `termux` | Android/Termux start, stop, status, and role-restart scripts + setup notes |
| `docs` | Banner, [codebase guide](docs/CODEBASE_GUIDE.md), [item system guide](docs/ITEM_SYSTEM.md), and [feature checklist](docs/FEATURES.md) |
| `global_config.example.json` | Example Redis/SQLite paths for launcher tooling |
| `velocity.toml.example` | Example Velocity proxy configuration template |

## Requirements

### Runtime

- **Java 25** (required by the Gradle toolchain, runtime, and Minestom backend).
- **Velocity 3.5.0** (the repo ships `proxy/velocity-3.5.0-SNAPSHOT-593.jar`; the nightly runtime bundle includes it).
- **SQLite** — embedded through `sqlite-jdbc`, no separate server process.
- **Redis-compatible server** on `127.0.0.1:6379` for ephemeral coordination. The Windows runtime bundle bundles a small Redis broker; on Termux, `redis` from Termux packages is used.
- A few GB of free disk space for the extracted runtime, maps, and dungeon assets.

### Building

- **JDK 25** (Temurin or another JDK 25 distribution).
- Git and network access for Gradle dependency resolution. The Gradle wrapper is included.
- **Rust toolchain** only if you want to build the Discord bot yourself.

### Phone/Termux

- Termux packages: `openjdk-25 redis zstd tar curl proot-distro aria2`
- Ubuntu proot rootfs: `proot-distro install ubuntu`
- Linux arm64 JDK 25 extracted to `~/tools/jdk25` (game roles run inside proot because Polar/zstd-jni need glibc and cannot load on Android bionic)
- Runtime extracted to `~/AscentRuntime` from the `nightly` release (`justenoughhypixel-runtime.7z`)

## Building from source

The Gradle build uses the Kotlin DSL and a Java 25 toolchain. Each executable module produces a shadow jar, and `gradlew build` builds all modules including the shared server jar.

```powershell
# Windows
.\gradlew.bat build
```

```bash
# Linux/macOS
./gradlew build
```

Useful targeted tasks:

```powershell
# Shared Minestom server jar: server/build/libs/JustEnoughHypixelServer.jar
.\gradlew.bat :server:shadowJar

# Velocity plugin: core-proxy/build/libs/CoreProxy.jar
.\gradlew.bat :core-proxy:shadowJar

# Stage a local runtime directory under dist/justenoughhypixel
bash scripts/stage-runtime.sh
```

`stage-runtime.sh` copies the server jar, Velocity runtime, CoreProxy, ViaVersion config, maps, configuration, dungeon resources, and launcher scripts into `dist/justenoughhypixel`. The GitHub Actions workflow (`.github/workflows/ci.yml`) builds the server, stages the runtime, adds the bundled Windows Redis broker and ViaVersion plugins, compresses the `.7z` runtime bundle, builds the Rust Discord bot, and updates the rolling [`nightly` release](https://github.com/akashwastakenfr/justenoughhypixel/releases/tag/nightly).

Build the Discord bot separately:

```powershell
cargo build --release --manifest-path discord-bot/Cargo.toml
# Output: discord-bot/target/release/jeh-discord-bot.exe
```

## Running locally (PC, no Docker)

The easiest way to run is the prebuilt runtime bundle from the latest nightly release; no local Gradle build or Docker is needed.

1. Download these assets from the [nightly release](https://github.com/akashwastakenfr/justenoughhypixel/releases/tag/nightly):
   - `justenoughhypixel-runtime.7z` — shared server jar, Velocity proxy, CoreProxy, ViaVersion plugins, assets, configs, and PowerShell launcher.
   - `jeh-discord-bot.exe` — optional Rust Discord bot.
2. Extract the archive to a folder with a few GB free (7-Zip, WinRAR, or Windows 11's built-in archive support).
3. Optionally copy `global_config.example.json` to `global_config.json` and adjust the SQLite path or Redis port.
4. From PowerShell in the extracted folder, start the stack:

```powershell
.\scripts\start-all.ps1
```

The launcher:

- Generates `forwarding.secret` on first run if it is missing.
- Starts the bundled Redis-compatible broker on `127.0.0.1:6379` if nothing is already listening there.
- Starts Velocity, then the lobby, hub, island, dungeon hub, and dungeon roles with role-specific heap limits.
- Writes logs to `logs/` and stores PIDs in `.jeh-pids.json`.

Stop everything with:

```powershell
.\scripts\start-all.ps1 -Stop
```

Run only selected roles with `-Only`, for example:

```powershell
.\scripts\start-all.ps1 -Only proxy,hub,dungeon
```

Defaults:

| Setting | Default |
| --- | --- |
| Proxy bind | `0.0.0.0:25565` |
| Lobby / Hub / Island / Dungeon Hub / Dungeon ports | `25567` / `25566` / `25568` / `25569` / `25570` |
| SQLite database | `data/justenoughhypixel.db` |
| Redis | `127.0.0.1:6379` |
| Proxy auth | Offline/cracked (`online-mode = false`) |

Join `localhost:25565` with any username. Backend ports (25566–25570) should stay bound to loopback and must not be exposed publicly: they trust Velocity's modern forwarding secret (`forwarding.secret`), which is generated locally and never committed. Only expose the proxy port.

The proxy runs Velocity with `velocity.toml`; the example template is `velocity.toml.example`. On a fresh database, the first launch fetches the item cache once (usually around 30 seconds), and other roles wait for initialization.

### Discord bot (optional)

The bot reads and writes the same SQLite file as the server. Create a `.env` next to `jeh-discord-bot.exe`:

```env
DISCORD_TOKEN=your-bot-token
GUILD_ID=your-guild-id
LINK_CHANNEL_ID=channel-where-discord-link-works
ADMIN_ROLE_IDS=comma,separated,role,ids
SQLITE_PATH=data/justenoughhypixel.db
```

Run `jeh-discord-bot.exe`. Slash commands are registered in the configured guild on startup. See [`discord-bot/README.md`](discord-bot/README.md) for command details and database tables.

## Phone / Termux deployment

The `termux/` scripts run the same runtime on Android using Termux plus an Ubuntu proot rootfs for the backend roles. Full notes live in [`termux/README.md`](termux/README.md).

### One-time setup

1. Install Termux packages:
   ```bash
   pkg install openjdk-25 redis zstd tar curl proot-distro aria2
   ```
2. Install the Ubuntu rootfs:
   ```bash
   proot-distro install ubuntu
   ```
3. Place a Linux arm64 JDK 25 in `~/tools/jdk25` and verify `~/tools/jdk25/bin/java -version`.
4. Extract the nightly runtime so `~/AscentRuntime` contains `velocity.jar`, `jars/JustEnoughHypixelServer.jar`, `maps/`, `configuration/`, and `plugins/`.
5. Keep the repository scripts available in `~/justenoughhypixel` (the hot-reload remote command expects that path).

### Start, inspect, and stop

```bash
bash termux/start.sh
bash termux/status.sh
bash termux/stop.sh
```

`start.sh` brings up Redis, Velocity, and then the lobby, SkyBlock hub, island, dungeon hub, and dungeon roles. Re-running it skips processes or ports that are already up. It also generates `forwarding.secret` on first run and enables `termux-wake-lock` when available. Once running, connect to `<phone-ip>:25565` in offline mode; over Tailscale, use the phone's Tailscale IP or MagicDNS name.

Restart a single role while iterating:

```bash
bash termux/restart-role.sh dungeon
```

Role names are `lobby`, `skyblock`, `island`, `dungeon-hub`, and `dungeon`. `status.sh` reports process/port state and recent `free -m` memory.

### Termux memory defaults

Each role runs in its own JVM inside proot Ubuntu. Override any heap via an environment variable before calling `start.sh`:

| Variable | Default heap |
| --- | --- |
| `PROXY_HEAP` | `256` MB |
| `LOBBY_HEAP` | `256` MB |
| `HUB_HEAP` | `576` MB |
| `ISLAND_HEAP` | `1024` MB |
| `DUNGEON_HUB_HEAP` | `320` MB |
| `DUNGEON_HEAP` | `640` MB |

For example: `ISLAND_HEAP=768 bash termux/start.sh`.

Runtime data defaults to `~/AscentRuntime/data/justenoughhypixel.db`, with logs in `~/AscentRuntime/logs/`. Ports match the local setup: proxy `25565`, lobby `25567`, hub `25566`, island `25568`, dungeon hub `25569`, dungeon `25570`, and Redis `6379` on loopback.

### Hot-reload dungeon from Windows

After changing backend code, [`scripts/hot-reload-dungeon.ps1`](scripts/hot-reload-dungeon.ps1) builds `:server:shadowJar`, uploads the new jar and `termux/restart-role.sh` to the phone over SSH, then restarts only the dungeon role and waits for port `25570`:

```powershell
.\scripts\hot-reload-dungeon.ps1 -PhoneHost 100.x.x.x
# Skip the Gradle build if the jar is already current:
.\scripts\hot-reload-dungeon.ps1 -PhoneHost 100.x.x.x -NoBuild
```

Default SSH parameters are user `admin`, port `8022`, and key `~/.ssh/phone_ed25519`; override with `-Port` and `-KeyPath`. Pass `-PhoneHost` for your own phone (the script's default host value is the maintainer's Tailscale address). The remote side expects the repo at `~/justenoughhypixel` and the runtime at `~/AscentRuntime`.

## Configuration

### Environment variables

| Variable | Used by | Default / notes |
| --- | --- | --- |
| `SQLITE_PATH` | Server roles, database layer, Discord bot | `data/justenoughhypixel.db` |
| `REDIS_HOST` | Server roles, proxy plugin | `127.0.0.1` in launchers and server code; set explicitly (proxy plugin falls back to `redis` if unset) |
| `REDIS_PORT` | Server roles, proxy plugin | `6379` |
| `ASCENT_ROLE` | `Bootstrap` fallback when no role argument is passed | `hub` |
| `ASCENT_SERVER_NAME` | Each role's registry/scoreboard identity | `lobby-1`, `hub-1`, `sbi-1`, `dh-1`, `dg-1` in launchers |
| `ASCENT_SERVER_TYPE` | Gameplay role behavior | `HUB`, `ISLAND`, `DUNGEON_HUB`, `DUNGEON` (omitted/defaults appropriately for lobby) |
| `ASCENT_SERVER_HOST` | Backend bind host | `0.0.0.0` |
| `ASCENT_SERVER_PORT` | Backend listen port | Per role (`25566`–`25570` in launchers) |
| `ASCENT_ADVERTISE_HOST` | Address registered for proxy transfer | `127.0.0.1` |
| `ASCENT_VELOCITY_SECRET` | Backend forwarding secret value | Optional; alternative to secret file |
| `ASCENT_VELOCITY_SECRET_FILE` | Backend forwarding secret file | `forwarding.secret` |
| `ASCENT_RUNTIME` | Termux scripts | `~/AscentRuntime` |
| `JAVA_BIN` | Termux `start.sh` / `run-game-inside.sh` | `java` for proxy; `~/tools/jdk25/bin/java` inside proot |
| `PROXY_HEAP`, `LOBBY_HEAP`, `HUB_HEAP`, `ISLAND_HEAP`, `DUNGEON_HUB_HEAP`, `DUNGEON_HEAP` | Termux `start.sh` | See table above |

`global_config.example.json` shows the corresponding JSON keys (`redis_host`, `redis_port`, `sqlite_path`) used by launcher configuration:

```json
{
  "redis_host": "127.0.0.1",
  "redis_port": 6379,
  "sqlite_path": "data/justenoughhypixel.db"
}
```

### Storage and secrets

- **SQLite** is the system of record: player profiles, co-ops, islands, worlds, Discord links, friend/party data, spawn points, and the item cache. It runs in WAL mode; do not commit `*.db`, `*.db-wal`, or `*.db-shm`.
- **Redis** stores only ephemeral coordination data — server pings, pub/sub, save locks, and queues. The Windows launcher and Termux script disable persistence (`--save "" --appendonly no`) and cap memory at 32 MB.
- **Secrets** — `forwarding.secret`, `global_config.json`, and `.env` are generated locally or supplied by the operator and are ignored by git. Never commit them or expose backend ports publicly.

Runtime data lives under `data/` and logs under `logs/` when using the bundled launchers; both are ignored by git.

## Commands and features

Commands are registered through the explicit list in `core-skyblock/.../cmds/CommandCatalog.java`. Common player and admin commands include:

| Area | Commands |
| --- | --- |
| Economy and progression | `/bank`, `/coin`, `/collection`, `/craft`, `/boostercookie`, `/skills`, `/levels`, `/setsblevel`, `/setxp`, `/xp`, `/hotm`, `/stat`, `/clear`, `/toggledropalert` |
| Items and menus | `/item`, `/itemlist`, `/getitemdata`, `/setreforge`, `/anvil`, `/enchanttable`, `/enchant`, `/effects`, `/gui`, `/minion`, `/recipes`, `/profiles` |
| Dungeons | `/dungeon`, `/droom`, `/cryptspot` |
| Teleports and servers | `/warp`, `/hub`, `/island`, `/lobby` |
| Social and utility | `/trade`, `/tradeaccept`, `/skin`, `/spawnmob`, `/gamemode` |
| Shops and administration | `/bz`, `/shop`, `/stop`, `/wipesb`, `/restart` |

Discord bot commands:

- `/discord link` — generate a short-lived verification code in the configured link channel.
- `/howtoverify` — post the verification guide embed.
- `/discordsearch ign:<name>` — admin lookup of the Discord account linked to an IGN.
- `/isverified identifier:<id-or-ign>` — admin verification-status lookup.
- `/historydc id:<discord-id>` / `/historymc ign:<name>` — admin link-history lookups.

See [`docs/FEATURES.md`](docs/FEATURES.md) for the current content counts and runtime behavior checklist.

## Documentation

- [`docs/CODEBASE_GUIDE.md`](docs/CODEBASE_GUIDE.md) — module responsibilities, registries, entry points, server role names, and ongoing cleanup order.
- [`docs/ITEM_SYSTEM.md`](docs/ITEM_SYSTEM.md) — item data files, Java `ItemDefinition` structure, and how to add custom items.
- [`docs/FEATURES.md`](docs/FEATURES.md) — feature checklist, commands, content counts, and verification list.
- [`termux/README.md`](termux/README.md) — concise Termux requirements, ports, and heap defaults.
- [`discord-bot/README.md`](discord-bot/README.md) — bot setup, slash commands, and SQLite tables.

## Project status

The project is actively being cleaned up and tuned while keeping the original gameplay content and assets intact. Notable completed work includes removing Docker/MongoDB/Node.js, moving storage to SQLite, rewriting the Discord bot in Rust, consolidating runtime artifacts around a shared server jar, embedding friend/party services in the proxy JVM, and adding Termux deployment scripts.

Work still in progress:

- Continued floor-specific dungeon implementations beyond the Entrance and Floor I (planned through Floor VII and Master Mode variants).
- Further splitting of remaining large classes (`SkyblockItem`, `ItemRegistry`, `BlockManager`) into focused loaders and handlers.
- Memory and tick-time tuning (async island saves, lazy world loading, bounded caches, JVM flags, and soak tests), plus merging hub/lobby/dungeon-hub worlds where safe.
- Full feature-parity test pass and final documentation/comment cleanup.

## Contributing and development notes

- **Add items in one place** — create an `ItemDefinition` in the appropriate category under `core-skyblock/.../item/items/` and register it in `ItemCatalog.all()`. See [`docs/ITEM_SYSTEM.md`](docs/ITEM_SYSTEM.md).
- **Commands and events are explicit** — register commands in `CommandCatalog` and events in `EventCatalog` rather than relying on classpath scanning.
- **Respect the module boundaries** — `commons` and `database` are shared libraries; gameplay lives in `core-skyblock`; role-specific startups live in the `skyblock.*` and `core-lobby` modules; `server` only bootstraps roles.
- **Test runtime behavior** — build with `./gradlew build`, run a role or the full stack, and check logs in `logs/`. The checklist in [`docs/FEATURES.md`](docs/FEATURES.md) lists core flows to verify after larger changes.
- **Keep secrets and runtime state out of git** — never commit `forwarding.secret`, `global_config.json`, `.env`, `*.db`, logs, or build output.

## Credits and disclaimer

JustEnoughHypixel is a fork of [Ascent Skyblock](https://github.com/HajimeOnodera/Ascent) by HajimeOnodera and contributors. The gameplay content, data files, maps, and dungeon assets originate from that project and remain under their respective terms.

Built with [Minestom](https://minestom.net/), [Polar](https://github.com/hollow-cube/polar), [Velocity](https://papermc.io/software/velocity), [SQLite](https://www.sqlite.org/), [Jedis](https://github.com/redis/jedis), and [Poise](https://github.com/serenity-rs/poise)/[Serenity](https://github.com/serenity-rs/serenity). Cross-version support uses [ViaVersion](https://github.com/ViaVersion/ViaVersion), ViaBackwards, and ViaRewind.

Hypixel SkyBlock is a game mode by Hypixel. JustEnoughHypixel is an unofficial fan project and is **not affiliated with, endorsed by, or associated with Hypixel, Mojang Studios, or Microsoft**. Minecraft is a trademark of Mojang Synergies AB.

## License

No repository-level `LICENSE` file is currently present in this repository. The Rust Discord bot crate (`discord-bot/Cargo.toml`) declares the MIT license for that crate; upstream Ascent code and bundled third-party artifacts, assets, and plugins remain subject to their original licenses and terms. Contact the maintainers before redistributing or using the project commercially.
