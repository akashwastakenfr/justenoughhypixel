# Item system

How items are structured and how to add or change one.

## Data files
- `configuration/skyblock/items/**/*.yml` — base item data: id, material, rarity, display name, stats, components.
- `configuration/skyblock/recipes/**/*.yml` — crafting recipes.
- Hypixel API item cache — seeded once into SQLite (`items` collection) on first start.

## Java item definitions
Custom behaviour lives under:

`core-skyblock/src/main/java/fun/ascent/skyblock/item/items/`

Organised by category:

| Folder | Contents |
| --- | --- |
| `swords/` | Swords and their right-click/sneak abilities (AOTD, AOTE, AOTV, AOTJ, Giant's Sword, Hyperion, Rogue Sword) |
| `bows/` | Shortbows (Juju, Terminator) |
| `armor/` | Set bonuses and armor definitions (End, Wither, Necron) |
| `helmet/` | Specialized helmets |
| `belt/`, `cloak/`, `equipment/`, `necklace/` | Accessories |
| `consumables/` | Potions, cookies, consumables |
| `bait/`, `tools/` | Fishing bait and tools |
| `modifiers/` | Anvil modifiers (Hot Potato Book, Recombobulator) |
| `misc/` | Dungeon Orb and other utility items |

## Adding an item
1. Put base data in `configuration/skyblock/items/...yml` (or rely on the API item id).
2. Create a class implementing `ItemDefinition` in the right category folder.
   - `getItemId()` — Hypixel API id.
   - `apply(builder)` — display name, description, stats, `ability(...)`.
   - `onRightClick(player)` — ability behaviour (if `ability()` returns a RIGHT_CLICK ability).
3. Register it in **one place**: `ItemCatalog.all()` in `item/items/ItemCatalog.java`.

`ItemDefinitions.init()` loads only `ItemCatalog` (no classpath scanning).
`ItemRegistry` applies definitions when loading items from SQLite / YAML, and
`SkyblockItem.fromStack()` / `refreshStoredStack()` rebuild stored items so
tooltips always stay in sync with definitions.

## Other registries
- Commands: `core-skyblock/.../cmds/impl` (auto-registered by `CommandHandler`).
- Events: `core-skyblock/.../events/impl` (auto-registered by `EventManager`).
- Entities: `core-skyblock/.../entity/mob/mobs/**` (registered by `EntityRegistry`).
- NPCs: `skyblock.hub/.../hub/npc`, `skyblock.dungeon_hub/.../dungeon_hub/npc`.
- Dungeon module: `skyblock.dungeon/.../dungeon` (world generation, rooms, mobs, NPCs, menus).
