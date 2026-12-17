# changes-accessories.md

Cross-file edits made by the Accessories agent (per updated cross-edit permission):

- `core-skyblock/src/main/java/fun/ascent/skyblock/menus/BagsMenu.java`
  - Rewritten to be functional: Accessory Bag entry shows live tier/capacity/stored/Accessory Power and opens `AccessoryBagMenu.open(player)`; other bags keep info click; `BagsMenu.open` calls `AccessoryManager.reapply(player)` first. No recursion (Accessory Bag -> `AccessoryBagMenu`, Go Back -> `BagsMenu`).
- `core-skyblock/src/main/java/fun/ascent/skyblock/item/items/ItemCatalog.java`
  - Registered 15 accessory definitions (`ZombieAccessories.*`, `SpeedAccessories.*`, `IntimidationAccessories.*`, `HealingAccessories.*`, `FireTalisman`, `LavaTalisman`, `NightVisionCharm`, `BatPersonTalisman`) plus imports.
- `core-skyblock/src/main/java/fun/ascent/skyblock/cmds/CommandCatalog.java`
  - Added `commands.add(new AccessoriesCommand());` after `EffectsCommand`.
- `core-skyblock/src/main/java/fun/ascent/skyblock/events/impl/PlayerJoinPostEvent.java`
  - In the existing `SkyblockPlayer effectPlayer` spawn block, added `fun.ascent.skyblock.accessories.AccessoryManager.reapply(effectPlayer);` after `restorePersistedEffects()` (kept all other agents' edits intact).
- `core-skyblock/src/main/java/fun/ascent/skyblock/events/impl/PlayerDisconnectCleanupEvent.java`
  - Added `fun.ascent.skyblock.accessories.AccessoryManager.handleDisconnect(player);` after `cancelEffectTasks()` to cancel Night Vision refresh tasks and clear caches.

No changes were made to `SkyblockPlayer`, `ProfilePlayer`, `ItemRegistry`, `PlayerRepository` or `Scoreboard` files.
