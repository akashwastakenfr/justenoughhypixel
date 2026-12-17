# Dungeon Gameplay handoff

## Ownership (current)
- Dungeon gameplay agent: `skyblock.dungeon/src/main/java/fun/ascent/skyblock/dungeon/{DungeonInstance,DungeonBalance,DungeonManager,BossArena}.java`, `npc/DungeonMortStartNPC.java`.
- Lighting specialist: `template/RoomTemplate.java`, `template/RoomTemplateLoader.java`, `DungeonLighting.java` (new).
- Menus agent: `gui/DungeonReadyMenu.java`.
- Items agent: `core-skyblock/.../mob/dungeon/DungeonMob.java`.

## Lighting specialist interfaces / current state
- Dimension: `DungeonManager.acquireInstance()` creates pooled containers with
  `InstanceManager#createInstanceContainer(DimensionType.OVERWORLD_CAVES, LightingChunk::new)`
  (fallback: default container + `setChunkSupplier(LightingChunk::new)`). No skylight/ceiling.
- `DungeonInstance.buildWorld()` order: preload all grid chunks -> `pasteRooms` -> `processDoors` ->
  `BossArena.build` (loads arena chunks) -> `clearSpawnRoomSigns` -> `placeRoomLights` (invisible
  `Block.LIGHT` level 12 near ceilings, 2-3 per cell) -> invalidate grid+arena chunks -> single
  `LightingChunk.relight(instance, instance.getChunks())` -> `collectSpawnPoints` -> `placeStartMort`.
- Careful: `RoomTemplate.paste` currently writes direct section palettes and was changed (while owned by
  gameplay) to clear `stateId == 0` cells (for pooled instance reuse) and rotate rails
  `shape` / jigsaw `orientation` / door `hinge`. Specialist should review/keep or replace.
- Requested helper: `DungeonLighting.relight(InstanceContainer instance, Collection<Chunk> chunks)` (or
  similar) that invalidates heightmaps/lighting and relights grid+arena chunks after paste. If added,
  DungeonInstance can call it instead of `LightingChunk.relight` (coordinate via handoff reply).
- `DungeonInstance.clearMarker` now sets marker blocks to AIR (was STONE_BRICKS).
- Spawn room signs are stripped by `clearSpawnRoomSigns()` after paste (all `*sign*` block keys -> AIR).

## Sidebar / stats reflection contract
`DungeonInstance` keeps these exact fields:
- `int bloodKeys`, `int witherKeys`
- `long startedAt` (ms epoch; 0 before run start)
- `Map<UUID, SkyblockPlayer> members`
- `Map<Object, RoomProgress> roomProgress`; `RoomProgress` has fields `int total`, `int alive`, `boolean activated`, `boolean cleared`, `List<Room> cells`
- `Map<Blessing, Integer> blessingStacks` (enum keys `LIFE`, `POWER`, `STONE`, `WISDOM`; values = total levels, room-clear orb adds 5)
- `int secrets`, `int puzzles` (default 0; sidebar counters)
- `String watcherModifier` (F5 modifier line), `int bossPhase`.
No public getter needed; fields remain reflection-readable.

## Blessings / orbs
- `DungeonInstance.Blessing` enum: Life/Power/Stone/Wisdom. Effect id `dungeon_blessings` applied via
  `SkyblockPlayer.applyEffect(id, Map<Stats,Double>, 3600)` then `refreshForDungeon()`; cleared in
  `completeDungeon`.
- Orb entities are `ItemEntity` with `setPickable(false)` and custom pickup in `tickRun` (`tickOrbs`):
  WITHER_KEY -> `Material.ENDER_EYE` (dark/purple), BLOOD_KEY -> `Material.FIRE_CHARGE` (red),
  BLESSING -> `Material.MAGMA_CREAM` (red ball) + particles. Auto-pickup radius 2.2; keys/blessings
  are not credited until picked up (probe/no-player fallback credits keys immediately).
- Sidebar agent: render Keys/Time/Cleared; dungeon no longer sends actionbar "Wither Keys...Mobs".
