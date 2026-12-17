# Items & Enchanting handoff (Lead: Enchant agent)

## Status — 2026-12-17
### Done (Lead, blockGui core)
- `menus/command/blockGui/BlockGuiSupport.java` (new): safe `giveOrDrop`, material count/remove (36 player slots + cursor), NBT-preserving rebuild merge (`preserveItemNbt`: unknown custom_data keys, uuid/timestamp, nested enchantments, custom_name), literal custom name helper.
- `menus/command/blockGui/EnchantingCosts.java` (new): 0–60 bookshelf cap, First Strike table max IV + real costs 20/30/40/75, lapis tier cost (1/1/2/2/3).
- `menus/command/blockGui/EnchantingTableMenu.java`: rewritten. Manual click handling (no shift-click into fillers), 15-row pagination (prev at 45, next at 53), level selector fixed to min..tableMax, XP + lapis deduction (apply), XP-only removal, lock messages, sounds, accurate failure lore, safe item/cursor return on close.
- `menus/command/blockGui/AnvilMenu.java`: rewritten. Single-item inputs, safe cursor/output handling, outputPending lock (no preview overwrite/dupe), rename via `BankSignGUI` (1 XP level, stashes into known empty player slots so cancelling cannot lose items), enchant book/item combining with applicability filter, damage repair via same-item combine, recombobulator, hot/fuming potato books, art of peace, reforge stone alias + rarity fee (5k/25k/100k/250k/500k/1M/2M), coin/XP checks, NBT preservation, explicit error output item + chat/sound.
- Compile note: `:core-skyblock:compileJava` currently blocked by unrelated in-progress errors in `accessories/AccessoryBagTier.java` and `pets/PetBonuses.java` (not in blockGui). Re-run after those agents finish.

### In progress (Lead, next)
- Enchantment registry expansion: missing vanilla/custom + ultimate enchants, conflicts, enchanting-level requirements, table-obtainable filtering, cost table.
- Enchantment effect hooks (combat/tools/armor/mining) without breaking stats/combat agents' edits.
- Enchanting/Alchemy/upgrade item lore + books + skill XP boost items.

### Helper scope (suggested, coordinate here before editing)
- Prefer new files under `item/items/modifiers/**` and `item/items/consumables/**` for upgrade/XP-boost item definitions (enchanted books, potato/fabled books if missing, reforge stones, dungeon upgrade items, skill XP boost items). Register them in `ItemCatalog` with a tiny diff and note here.
- Avoid editing `menus/command/blockGui/**`, `enchantment/EnchantmentRegistry.java`, `EnchantmentNBT.java` while Lead is editing; post interface requests here instead.
- When adding items: build `SkyblockItem` lore from API cache where possible; don't duplicate stats already in API data; no fake stats.

## Interfaces / contracts
- Enchantment keys: `EnchantmentRegistry#getKey()` = lowercase display name, spaces -> `_`; stored in custom_data `enchantments` compound as ints.
- `EnchantmentRegistry` enum name is stable API; adding entries only appends (do not reorder/remove existing names).
- `Enchantment` interface: existing `getDescription(level)`, `getLevelCosts()`, `getCategories()`, `getBookshelfRequirement()`; new methods should be `default` to avoid breaking implementations.
- Enchanting table filters via `EnchantingCosts.isTableObtainable(registry)` and `tableMaxLevel`; update those when adding non-table/ultimate enchants.
- Anvil uses `EnchantmentRegistry.forItemType(ItemType)` for applicability and `getMaxLevel()` for cap; conflict checks belong in `EnchantmentNBT`/registry default helpers.

## Known gaps
- Ultimate enchants and many vanilla enchants (Power, Infinite Quiver, Overload, Feather Falling, Smite/Power tiers etc.) not yet registered.
- Combat hooks currently hardcode only existing 33 enchantments; new ones need handlers in `CombatCalculator` / `CombatListener` / tool listeners.
- Reforge stones beyond alias list rely on API rarity for cost; missing reforge enum definitions cannot apply yet.
- No automated tests in repo; verification via compile + focused static probes.
