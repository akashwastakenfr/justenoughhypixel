# Accessories / Accessory Bag handoff

## Files added
- `core-skyblock/.../accessories/Accessory.java`, `AccessoryEffect.java`, `AccessoryBagTier.java`
- `core-skyblock/.../accessories/AccessoryRegistry.java`: metadata for 15 accessories (id, rarity, Accessory Power, stats, lore, special effect, canonical stack builder).
- `core-skyblock/.../accessories/AccessoryManager.java`: persistence, bonus calculation, effect application, Night Vision task, special-effect helpers.
- `core-skyblock/.../accessories/AccessoryBagMenu.java`: Hypixel-style Accessory Bag GUI (6 rows; 45 accessory slots, controls in bottom row).
- `core-skyblock/.../accessories/AccessoriesProbe.java`: standalone probe.
- `core-skyblock/.../item/items/accessories/**`: `AccessoryItem` + `ZombieAccessories`, `SpeedAccessories`, `IntimidationAccessories`, `HealingAccessories`, `FireTalisman`, `LavaTalisman`, `NightVisionCharm`, `BatPersonTalisman`.
- `core-skyblock/.../cmds/impl/AccessoriesCommand.java`: `/accessories` command.

## Files touched (cross-edit, see changes-accessories.md)
- `menus/BagsMenu.java` (rewritten; Accessory Bag entry opens `AccessoryBagMenu`, no recursion)
- `item/items/ItemCatalog.java` (registered 15 accessory definitions)
- `cmds/CommandCatalog.java` (`commands.add(new AccessoriesCommand());`)
- `events/impl/PlayerJoinPostEvent.java` (`AccessoryManager.reapply(effectPlayer)` on spawn/join)
- `events/impl/PlayerDisconnectCleanupEvent.java` (`AccessoryManager.handleDisconnect(player)`)

## Persistence contract (`PlayerRepository`)
- `skyblock.accessories` — JSON list of accessory item ids in slot order, e.g. `["SPEED_RING","ZOMBIE_ARTIFACT"]`.
- `skyblock.accessory_bag_tier` — integer tier `0..7`, default `0`.
- Tiers (`AccessoryBagTier`): `3, 9, 15, 21, 27, 33, 39, 45` slots.
  Upgrade costs from tier N to N+1: `10k, 50k, 250k, 1M, 2.5M, 5M, 10M` coins.
- Unknown ids are ignored on load; out-of-range tiers are clamped. Stored list order = bag slot order.
- Only the first `slots()` entries are active if a bag is downgraded; entries are not deleted.

## AccessoryManager API (main hooks)
- `Map<Stats, Double> computeBonuses(SkyblockPlayer player)` — combines Accessory Bag + carried inventory (skips main-hand slot to avoid double-counting item stats already added by `SkyblockPlayer`), family-deduped by highest tier; Bat Person adds `+2 Defense/Strength/Intelligence` per summoned bat.
- `Map<Stats, Double> computeBonuses(Collection<String> carriedIds, int summonedBats)` — pure helper (probe/commands).
- `void reapply(SkyblockPlayer player)` — computes bonuses and calls `player.applyEffect("accessories", bonuses, 2_592_000)` (30 days) which refreshes stats/ActionBar; also syncs Night Vision I if Night Vision Charm is active. **Called from `PlayerJoinPostEvent` on spawn, from `BagsMenu.open`, and after every bag change.**
- `int getAccessoryPower(SkyblockPlayer player)` / `getAccessoryPower(UUID)` — Accessory Power (formerly Magical Power) from the highest tier of each family stored in the bag (Common 3, Uncommon 5, Rare 8, Epic 12, Legendary 16, Mythic 22, Divine 28).
- `AccessoryBagTier getTier(SkyblockPlayer)`; `int getBagSlots(SkyblockPlayer)`; `List<String> getBagIds(SkyblockPlayer)`; `boolean addToBag(SkyblockPlayer, String id)`; `String removeFromBagAt(SkyblockPlayer, int index)`; `boolean setTier(SkyblockPlayer, int tier)`; `boolean upgradeTier(SkyblockPlayer)`.
- UUID variants of the above for persistence/tests (`getTier(UUID)`, `getBagIds(UUID)`, `addToBag(UUID,String)`, `removeFromBagAt(UUID,int)`, `setTier(UUID,int)`, `getAccessoryPower(UUID)`, `clearCache(UUID)`, `reload(UUID)`).
- Special effect helpers for combat/listeners (not wired into CombatListener yet):
  - `double getUndeadDamageReduction(SkyblockPlayer)` (5/10/15%), `double reduceUndeadDamage(SkyblockPlayer, double damage)`
  - `int getIntimidationLevel(SkyblockPlayer)` (1/5/25), `boolean shouldIgnoreMob(SkyblockPlayer, int mobLevel)`
  - `boolean hasFireImmunity(SkyblockPlayer)`, `boolean hasLavaImmunity(SkyblockPlayer)`, `boolean hasNightVisionCharm(SkyblockPlayer)`
  - `int getSummonedBats(SkyblockPlayer)` / `void setSummonedBats(SkyblockPlayer, int count)` — bat systems call this to update Bat Person Talisman bonus.
- `void handleDisconnect(Player player)` — cancels Night Vision refresh task + clears caches; called from `PlayerDisconnectCleanupEvent`.

## Implemented accessories (exact Wiki rarities/values as of 2026-12)
| Item ID | Rarity | AP | Effect |
| --- | --- | --- | --- |
| `ZOMBIE_TALISMAN` / `ZOMBIE_RING` / `ZOMBIE_ARTIFACT` | Common / Uncommon / Rare | 3 / 5 / 8 | -5% / -10% / -15% damage from Undead mobs |
| `SPEED_TALISMAN` / `SPEED_RING` / `SPEED_ARTIFACT` | Common / Uncommon / Rare | 3 / 5 / 8 | +1 / +3 / +5 Speed |
| `INTIMIDATION_TALISMAN` / `INTIMIDATION_RING` / `INTIMIDATION_ARTIFACT` | Common / Uncommon / Rare | 3 / 5 / 8 | Level 1 / 5 / 25 mobs no longer target you |
| `HEALING_TALISMAN` / `HEALING_RING` | Common / Uncommon | 3 / 5 | +2 / +4 Vitality |
| `FIRE_TALISMAN` | Common | 3 | Fire damage immunity |
| `LAVA_TALISMAN` | Uncommon | 5 | Immunity to most lava damage |
| `NIGHT_VISION_CHARM` | Common | 3 | Permanent Night Vision I |
| `BAT_PERSON_TALISMAN` | Common | 3 | +2 Defense/Strength/Intelligence per summoned bat |

Family dedup: only the highest tier of each upgrade line counts (zombie / speed / intimidation / healing / bat_person). `fire`, `lava`, `night_vision` stand alone. Accessories work from the Accessory Bag or player inventory; Accessory Power only counts bag contents.

## ItemCatalog registration lines (already added)
```java
items.add(new ZombieAccessories.Talisman());
items.add(new ZombieAccessories.Ring());
items.add(new ZombieAccessories.Artifact());
items.add(new SpeedAccessories.Talisman());
items.add(new SpeedAccessories.Ring());
items.add(new SpeedAccessories.Artifact());
items.add(new IntimidationAccessories.Talisman());
items.add(new IntimidationAccessories.Ring());
items.add(new IntimidationAccessories.Artifact());
items.add(new HealingAccessories.Talisman());
items.add(new HealingAccessories.Ring());
items.add(new FireTalisman());
items.add(new LavaTalisman());
items.add(new NightVisionCharm());
items.add(new BatPersonTalisman());
```

## Command (already added to CommandCatalog)
`/accessories` (aliases `/accessorybag`, `/acc`):
- `/accessories` — open Accessory Bag GUI
- `/accessories upgrade` — buy next tier with coins
- `/accessories list` — list implemented accessories
- `/accessories give <id>` — give an accessory (builds stack directly from `AccessoryRegistry`, independent of the Hypixel API item cache)
- `/accessories giveall` — give one of every accessory
- `/accessories tier <0-7>` — set tier directly (testing/admin)

## Probe
Run with `:core-skyblock` runtime classpath (after compile):
`java -cp "<runtimeClasspath>" fun.ascent.skyblock.accessories.AccessoriesProbe`
Covers registry/rarities/AP, family-dedup bonus computation, Bat Person per-bat, item definitions + lore + canonical stack build, tier table, menu classes/titles/slot mapping/BagsMenu entry, and SQLite-backed persistence roundtrip (`skyblock.accessories`, `skyblock.accessory_bag_tier`, relog reload, capacity/duplicate rejection, sanitisation).

## Remaining hooks (not wired)
- `CombatListener`/mob targeting: call `AccessoryManager.reduceUndeadDamage(player, damage)` for Undead mob damage, `AccessoryManager.shouldIgnoreMob(player, mobLevel)` for mob AI targeting, fire/lava immunity helpers on environmental damage.
- Bat Pet / Spirit Sceptre / Witch Mask: call `AccessoryManager.setSummonedBats(player, count)` so Bat Person Talisman grants its per-bat stats.
- God Potion expiry can clear vanilla Night Vision; our 15s refresh task restores Night Vision I for charm owners automatically if the player still has the charm.
