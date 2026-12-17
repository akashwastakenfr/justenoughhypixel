# Codebase guide

## Modules
| Module | Role |
| --- | --- |
| `commons` | Shared utilities, GUI framework, NPC base, Redis/Proxy helpers (`ServerNames`, `ProxyTransfer`) |
| `database` | SQLite layer (`PlayerRepository`, item/profile/world repositories) |
| `core-skyblock` | Core SkyBlock gameplay: players, items, stats, skills, collections, menus, commands, events, dungeons API |
| `core-lobby` | Main Hypixel lobby server |
| `skyblock.hub` | SkyBlock Hub server (world + 87 hub NPCs) |
| `skyblock.island` | Private island server |
| `skyblock.dungeon_hub` | Dungeon Hub server (Mort, Malik, Ophelia) |
| `skyblock.dungeon` | Catacombs generator, rooms, mobs, bosses, ready room, rewards |
| `core-proxy` | Velocity plugin: routing, party/friend services, Discord sync |
| `server` | `Bootstrap` role launcher that builds the single fat `JustEnoughHypixelServer.jar` |

## Registries & entry points
- **Items**: `core-skyblock/.../item/items/ItemCatalog.java` → explicit list of custom `ItemDefinition`s.
  Base item data in `configuration/skyblock/items/**/*.yml`. See `docs/ITEM_SYSTEM.md`.
- **Commands**: `core-skyblock/.../cmds/CommandCatalog.java` → explicit list (no classpath scanning).
- **Events**: `core-skyblock/.../events/impl` (auto-registered by `EventManager`) plus listener classes
  (`ProfileListener`, `SkyblockChatListener`, `BestiaryService`, `RegionListener`, `IslandSystemListener`).
- **Mobs**: `core-skyblock/.../entity/mob/mobs/**` scanned by `EntityRegistry`.
- **NPCs**: 
  - Hub: `skyblock.hub/.../hub/npc` scanned by `HubManager`.
  - Dungeon Hub: `skyblock.dungeon_hub/.../dungeon_hub/npc` registered in `DungeonHubManager`.
  - Dungeon ready room: `skyblock.dungeon/.../dungeon/npc/DungeonMortStartNPC` per instance.
- **Dungeons**: `skyblock.dungeon/.../dungeon`
  - `generation/` layout generator (`DungeonGenerator`, rooms, shapes, pathfinder)
  - `template/` `.droom` loader/paster (lazy, memory friendly)
  - `DungeonInstance` builds the world, locks/opens doors, spawns Mort, tick loop, mobs, boss, completion
  - `gui/` ready menu, floor picker, Ophelia/Malik menus are in `core-skyblock/.../dungeon/gui`

## Server roles / Redis names
- `lobby-1` main lobby
- `hub-1` SkyBlock Hub
- `sbi-1` private island server
- `dh-1` Dungeon Hub
- `dg-1` dungeon server

Lookups use `fun.ascent.common.redis.ServerNames` with legacy fallbacks (`skyblock`, `island`,
`dungeon-hub`, `dungeon-*`).

## Ongoing cleanup order
1. ✅ Items: explicit `ItemCatalog` + category folders + docs.
2. ✅ Commands: explicit `CommandCatalog`.
3. ✅ Events: explicit `EventCatalog` (no classpath scanning).
4. Next: split remaining large god-classes (`SkyblockItem`, `ItemRegistry`, `BlockManager`) into focused loaders/handlers.
5. Dungeon: floor-specific implementations — ✅ Entrance (Watcher waves + shield), ✅ Floor I (Bonzo balloons + Undead Finale revive); next F2 Scarf → F3 ... → F7, Master Mode variants.
