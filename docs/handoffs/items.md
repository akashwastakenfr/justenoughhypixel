# Items / Dungeon loot handoff

## Item definitions implemented (registered in `ItemCatalog`)
- `fun.ascent.skyblock.item.items.swords.DarkClaymore` (`DARK_CLAYMORE`) — no active ability; stats/rarity/flavor from Hypixel API cache (+500 dmg, +100 str, +100% cd, +2 Swing Range).
- `fun.ascent.skyblock.item.items.swords.LividDagger` (`LIVID_DAGGER`) — Throw RIGHT_CLICK (150 mana, 5s cd); passive behind crit description. Uses `CombatCalculator` + ray target.
- `fun.ascent.skyblock.item.items.swords.ShadowFury` (`SHADOW_FURY`) — Shadow Fury RIGHT_CLICK (0 mana, 15s cd): teleport/strike up to 5 mobs within 12 blocks.
- `fun.ascent.skyblock.item.items.swords.SpiritSceptre` (`BAT_WAND`) — Guided Bat RIGHT_CLICK (200 mana): 2,000 + 0.2×Int explosion in 6 block radius.
- `fun.ascent.skyblock.item.items.swords.DreadlordSword` (`CRYPT_DREADLORD_SWORD`) — base tier stats applied from tiered API table (+52 dmg/+23 str/+85 int); Dreadlord RIGHT_CLICK (40 mana): 500 + 0.3×Int explosion radius 3.
- `fun.ascent.skyblock.item.items.swords.SilentDeath` (`SILENT_DEATH`) — base tier stats (+85 dmg/+31 str/+9% cd/+1% cc); Shadowstep RIGHT_CLICK (60s cd): teleport behind target ≤20 blocks, +25 Strength 10s via `applyEffect("shadowstep_strength", ...)`.
- `fun.ascent.skyblock.item.items.swords.Conjuring` (`CONJURING_SWORD`) — base tier stats (+68 dmg/+36 str/+85 int), Guided Sheep cooldown passive description.
- `fun.ascent.skyblock.item.items.bows.Terminator` (`TERMINATOR`) — right-click fires 3 arrows (0.5s internal cooldown, crit chance /4, 32 block hitscan, no entity projectile), Charge `T1/T2/T3!` action bar; Salvation available on sneak + right-click while charged (and `onLeftClick` implemented for future left-click wiring), 32 block beam up to 5 targets, always crit, 0.25s internal cooldown, Soulflow 1 shown in tooltip. `ShortbowRegistry` already contains `TERMINATOR`.
- `fun.ascent.skyblock.item.items.bows.LastBreath` (`LAST_BREATH`) — lore description only; passive defense shred needs an arrow-hit hook outside items ownership.

## Other classes / contracts
- New item classes use existing `ItemDefinition`: `apply` adds `ability(...)`/`description(...)`; stats parsed from API data are NOT duplicated in definitions (except tiered-only API items above where base stats are added).
- `DungeonMob.dropTable()` now returns official-style loot: essence 10%, set pieces/2.5% gear, thematic low vanilla drops, boss bonus (fragments/gear/Wither Essence; `DARK_CLAYMORE` 0.1% only boss level ≥300). Drops build `SkyblockItem` stacks via `ItemRegistry.getItem(id)` and fall back to a local `SkyblockItem` when registry/API not loaded; essence IDs (`UNDEAD_ESSENCE`, `WITHER_ESSENCE`, `SPIDER_ESSENCE`, `ICE_ESSENCE`, `DIAMOND_ESSENCE`, `GOLD_ESSENCE`, `DRACONIC_ESSENCE`) are created locally if missing.
- No constructor/signature/display-name changes to `DungeonMob`.

## Follow-ups for orchestrator
- Add left-click listener hook → call `ItemDefinition.onLeftClick(player)` (Terminator Salvation; otherwise sneak + right-click works).
- Optional bow/arrow hit hook for Last Breath defense shred and Livid Dagger behind-crit bonus.
- `ShortbowRegistry` (not owned here) should also include `STARRED_TERMINATOR` and `STARRED_ITEM_SPIRIT_BOW` if starred variants are to show Shortbow lore.
- Starred variants (`STARRED_TERMINATOR`, `STARRED_LAST_BREATH`, `STARRED_BAT_WAND`, `STARRED_SHADOW_FURY`) are not separately registered as definitions (API stats/rarity load normally).
