# Agent Coordination Board

All agents: read before editing. Chinese reasoning/reports (save tokens); keep code/paths/values exact. Do not commit, push, or touch phone unless orchestrator says.

## Cross-edit permission (updated)
Any agent may edit ANY file in the repo if needed to complete their feature, avoid disruption, or fix inefficiency. Rules:
1. Check `docs/handoffs/*.md` and this board first.
2. Prefer minimal targeted edits; never revert or reformat someone else's work.
3. If you touch a file owned by another lead, write a short note in `docs/handoffs/changes-<your-area>.md` (what/why/API changes) and mention it in your final report.
4. Shared roots (`SkyblockPlayer`, `ItemCatalog`, `CommandCatalog`, `EventCatalog`, `Main`, build files, workflows, start scripts) may be edited when needed, but keep diffs small and compile.
5. Do not duplicate a feature already complete; improve it in place.

## Categories / leads / ownership
- **Dungeon**: Gameplay (`DungeonInstance`, `DungeonBalance`, `DungeonManager`, `BossArena`, `DungeonMortStartNPC`, flow/bosses/mobs/blessings), Lighting/Paste specialist (`RoomTemplate*`, `DungeonLighting`), Dungeon Gear (new files `item/items/armor/dungeon/**`, `item/items/swords/dungeon/**`, report classes for catalog), Dungeon Likeness Verifier (read-only check + may patch/fix).
- **Items & Enchanting (Lead: Enchant agent)**: `menus/command/blockGui/**`, `enchantment/**`, item lores/skills/enchantment books/potato books/upgrade items, may coordinate catalog registrations; Items agent (`DarkClaymore`, `Terminator`, swords/bows, `DungeonMob` drops); helper agent for enchanting/upgrade items.
- **Stats / Combat / HUD**: `SkyblockPlayer`, `player/actionbar/**`, `player/stats/**`, `player/combat/**`, `player/scoreboard/**`, `ActionBar`, `SkyblockMenu`, `EquipmentMenu`, `ItemTeleport`; Stats Likeness Verifier.
- **Core systems**: Slayers (`slayer/**`, exact Hypixel), Pets (`PetsMenu`, `pets/**`, items), Brewing/Potions (`brewing/**`, Alchemy skill/universal effects), Accessories (`BagsMenu`, `accessories/**`), Auction (`auction/**`), Minions (stopped/cancelled), Bazaar (stopped/cancelled), Fishing (stopped/cancelled).
- **Mining & World**: Mining/HOTM (`hotm/**`, commissions; may propose/build new mining server role + exact Dwarven Mines map/assets with Efficiency Manager coordination), Mining Researcher + Mining Likeness Verifier.
- **Oversight**: Efficiency Manager (`scripts/**`, `.github/workflows/**`, `termux/**`), Flaw Finders 1/2/3 (read-only), Research Checker (`docs/research/CHECK_REPORT.md`), Informer (every ~3 min summary), Tester/Feedback coordinator, Workflow Advisor (prompting/management recommendations).
- **Research**: R1 dungeon UI, R2 items/dungeon, R3 core systems, R4 stats/UI, R5 assets -> `docs/research/*.md`; R6 mining.

## Shared contracts
- `DungeonInstance` reflection fields for sidebar: `bloodKeys`, `witherKeys`, `startedAt`, `members`, `roomProgress` (value has `total`/`cleared`), `blessingStacks` (Map<?, Number>), plus optional `secrets`, `puzzles`.
- `SkyblockPlayer` public hooks: `applyEffect(id, Map<Stats,Double>, seconds)`, `clearEffect(id)`, `refreshForDungeon()`, `maxStat`, `playerStat`, `maxMana()`, `syncVanillaHealth()`, `setEtherwarpDisabled`, `isInDungeon`, God Potion pause helpers.
- New item definitions: create class implementing `ItemDefinition`; report `package.ClassName` and request catalog registration (or add to `ItemCatalog` carefully if needed per cross-edit rules).
- New commands/listeners: report class + registration line; may edit catalogs if required (small diffs).
- Handoffs in `docs/handoffs/<area>.md`; research in `docs/research/<area>.md`; verification in `docs/verification/<area>.md`.

## Communication
- Concise Chinese final reports: what changed, evidence/probes, blockers, what user should test.
- No idle agents doing redundant work; if blocked, report immediately.
