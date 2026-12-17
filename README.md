# JustEnoughHypixel

Ascent-based Hypixel SkyBlock server running on Minestom + SQLite (no Docker), deployable on PC or Android via Termux.

## Quick Start

### PC
```powershell
.\gradlew.bat build
.\gradlew.bat :server:shadowJar
# runtime bundle is under server/build/runtime after CI/stage-runtime
scripts\start-all.ps1
```

### Phone (Termux)
```bash
cd ~/justenoughhypixel
bash termux/start.sh
bash termux/status.sh
bash termux/stop.sh
bash termux/restart-role.sh dungeon
```

Connect through Velocity on port `25565` (offline/cracked join supported).

## Layout

| Module | Purpose |
| --- | --- |
| `commons` | Shared utilities, GUI base, NPC base, Redis/Proxy helpers |
| `database` | SQLite persistence |
| `core-skyblock` | SkyBlock core: players, stats, items, menus, commands, events, economy |
| `core-lobby` | Main lobby server |
| `core-proxy` | Velocity proxy plugin |
| `skyblock.hub` | SkyBlock Hub |
| `skyblock.island` | Player islands |
| `skyblock.dungeon_hub` | Dungeon Hub |
| `skyblock.dungeon` | Catacombs generation, bosses, doors/keys, arena |
| `server` | Shared server jar and bootstrap |

Server roles: `lobby-1`, `hub-1`, `sbi-1`, `dh-1`, `dg-1`.

## Docs

- [Codebase guide](docs/CODEBASE_GUIDE.md)
- [Item system](docs/ITEM_SYSTEM.md)

Fan project; not affiliated with Hypixel, Mojang, or Microsoft.
