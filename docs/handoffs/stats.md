# Stats / ActionBar / Scoreboard handoff

## Public SkyblockPlayer hooks
- `maxStat(Stats)`, `playerStat(Stats)`, `maxMana()` (=100+Intelligence), `getEffectiveHealth()` = HP*(Def+100)/100.
- `applyEffect(id, Map<Stats,Double>, seconds)`, `clearEffect(id)`, `cancelEffectTasks()`.
- God Potion / dungeon pause: `isInDungeon()`, `isInDungeonHub()`, `isDungeonPaused()`,
  `setDungeonPaused(boolean)`, `refreshForDungeon()`, `isGodPotionSuspended()`,
  `isGodPotionActive()`, `getGodPotionRemainingSeconds()`.
  Dungeon agent: call `player.setDungeonPaused(true/false)` or `refreshForDungeon()` on floor enter/leave;
  vanilla effects removed in Catacombs, timer frozen (wall-clock), restored on leave; `kill()` clears `dungeon_potion`.
- Etherwarp F7: `setEtherwarpDisabled(boolean)` / `isEtherwarpDisabled()`.
- Hearts sync: `syncVanillaHealth()` sets `Attribute.MAX_HEALTH = hearts*2` (10..20 hearts by max HP thresholds),
  vanilla health = ratio * hearts*2, `setAdditionalHearts` = Absorption ratio; never use vanilla `getHealth()` as SkyBlock HP.
  Pure helpers: `heartsForMaxHealth(max)`, `vanillaMaxHealthFor(max)`, `vanillaHealthFor(cur,max)`, `vanillaAbsorptionFor(abs,max)`.

## Combat
- `CombatCalculator.computeMeleeDamage(base, strength, critDamage, isCrit, targetDefense, enchantBoost)`.
- `CombatCalculator.applyAbilityDamage(base, abilityDamage)` / `abilityDamage(player, base)`; Hyperion/Giant's Sword/AotD use it.
- `CombatListener.attackCooldownMs(attackSpeed)`; Ferocity strikes in `CombatListener`; Magic Find in `MobDrop`.
- Health regen loop scales with Health Regen & Vitality.

## ActionBar
- `ActionBarManager.refreshDisplay(player)` / `refreshDisplay(player, maxHp, def, maxMana)` (cached stats, catches Exception).
- Sections: HEALTH `x/x❤`, DEFENSE (hidden when 0) `x❈ Defense`, MANA `x/x✎ Mana`; NO Vitality display.
- Ability mana replacement uses DEFENSE section: `-N Mana (Ability)`.

## Scoreboard / Tab (reflection)
- `player/scoreboard/DungeonSidebarInfo` reflects `DungeonManager.get().getDungeon(uuid)` and DungeonInstance fields:
  `floor()`, `bloodKeys`, `witherKeys`, `startedAt`, `members`, `roomProgress{total,cleared}`, `blessingStacks`.
  Missing fields/classes safely return null/defaults; no exceptions escape.
  Party class letter: reflects `DungeonReadyMenu.SELECTED_CLASS` / `DungeonFloorMenu.SELECTED_CLASS`, fallback main-hand material.
- Dungeon sidebar: date/time, `⏣ The Catacombs (F/M)`, Keys, Time Elapsed, Cleared, blank, party `[B/A/M/T/H] name health❤`, `mc.hypixel.fun`.
- Normal sidebar: header/date/location/economy/live StatsBlock (Health/Defense/Strength/Crit/Mana/Speed/Intelligence/Ability Dmg)/objective/footer.
- Tab header: SKYBLOCK/date-time + Info + Profile (Profile/SB Level/Purse/Bits/Bank).
  Tab footer: Stats (Health/Defense/Strength/Speed/Crit Chance/Crit Damage/Intelligence/Mana) + Dungeon Stats (when in dungeon) + `mc.hypixel.fun`.

## Performance / safety updates
- `SkyblockPlayer.syncVanillaHealth`: skips before online+instance (config phase safe), only sends `MAX_HEALTH`/health/absorption when changed; `PlayerJoinPostEvent` resyncs after spawn.
- `ScoreboardSnapshot.capture(player)` computes live stats/dungeon snapshot ONCE per 4-tick update; sidebar `update(snapshot)` and tab header/footer reuse it.
- `DungeonSidebarInfo`: reflection Methods/Fields cached statically (manager, dungeon fields, RoomProgress fields, floor methods, class getters/maps); class lookup cached; supports future `getSelectedClass(UUID)`/`getMemberClass(UUID)`/`selectedClassOf(UUID)` + `SELECTED_CLASS` + material fallback.
- Secrets/Puzzles lines hidden unless reflected fields exist and >0.

## Persistence / safety
- `ProfilePlayer`: `ensureLevelStatRewards()` backfills level rewards (idempotent, batched); `addToStat` immediate persist+refresh; level-up uses one batch flush.
- `SkyblockPlayer.loadProfiles` try/catches invalid `last_profile_id` and clears field; `setActiveProfile` clears old refs.
-Source files are UTF-8 (verified zero U+FFFD bytes); console codepage may display symbols as `?` — do not treat as mojibake.
