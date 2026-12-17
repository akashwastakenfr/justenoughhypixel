# Core profile persistence rebuild handoff

## Files changed / added (ownership respected)
- `core-skyblock/.../player/profiles/ProfileManager.java` (rewritten)
- `core-skyblock/.../player/profiles/SkyblockProfile.java` (hardened `postLoad`, synchronized `generateIsland`, null guards, SLF4J)
- `core-skyblock/.../data/SkyblockDataHandler.java` (tolerant load/save, synchronized, per-key logs, defaults)
- NEW `core-skyblock/.../player/profiles/ProfileStore.java` (new persistence helper, same package)
- NEW `core-skyblock/src/test/java/.../player/profiles/ProfilePersistenceProbe.java` (headless probe, temp SQLite)
- `SkyblockPersistence.java` was NOT edited (outside ownership). It is now unused by `ProfileManager`; main agent should delete it or make it delegate to `ProfileStore`.

## Interfaces
### ProfileStore (new, same package)
- `saveProfile(SkyblockProfile) -> boolean` : per-profile ReentrantLock, tombstones deleted ids, Redis save-lock set/clear (failures rate-limited), writes profile doc then island safely.
- `saveProfiles(Collection<SkyblockProfile>) -> Set<UUID>` : stable lock order, builds all docs, one `Database.putAll` SQLite transaction, then island saves. Returns persisted ids.
- `buildDocument(profile) -> Document` / `saveProfile` document schema unchanged: `name, minion_slots, minions_crafted, unique_minions_crafted, lastUpdated, collections, recipes, bank_coins, bank_limit, last_claimed_interest_month, bank_transactions, members` (+ `_id` set by Database).
- `loadProfile(UUID)` / `loadProfileFromDocument(UUID, Document)` : tolerant legacy/corrupt parser (numbers as Number/String, non-string list entries skipped, invalid member UUID skipped with warn, corrupt member data => defaults, corrupt datapoint reset in `SkyblockDataHandler`). Repairs `ProfilePlayer` fields without clobbering STATS.
- `listProfileDocumentsForPlayer(UUID)` : one row-by-row SQL scan; corrupt JSON rows / invalid row UUIDs logged & skipped; embedded `_id` normalized to row id. No N+1 per-profile DB read on login.
- `deleteProfile(UUID)` : tombstone + delete profile doc + unload island + delete island row; stale/queued saves refused after tombstone.
- `awaitRemoteSave(UUID)` : Redis cross-server saving-lock wait (5s, interrupt-safe, logs timeout).
- `repairPlayerFields(ProfilePlayer)` package-private, called from `SkyblockProfile.postLoad` and loader.
- `clearTombstone(UUID)` if a deleted UUID is ever reused.

### ProfileManager
- `public static final Map<UUID,SkyblockProfile> profiles = new ConcurrentHashMap<>()` (was HashMap; `profiles.remove/get/put` callers still compile).
- Existing `getProfile`, `getPlayerProfile`, `createProfile`, `saveProfile`, `loadProfilesForPlayer`, `saveAllProfiles`, `unloadProfileForPlayer`, `register` preserved.
  - `saveProfile(UUID)` = immediate durable save (synchronous) via `flushProfile(UUID) -> boolean`; updates throttle timestamp.
  - `register(profile)` NO LONGER writes DB on every load (fixes write amplification/start overwrite); `createProfile` persists once itself.
  - `loadProfilesForPlayer` reuses already-loaded live profile instance when a co-op member joins the same JVM (no overwrite of online player's object); skips corrupt docs; adds missing member entry with warn.
- New: `markDirty(UUID)`, `autoSaveTick() -> int`, `startAutoSave()`, `stopAutoSave()`, `setAutoSaveInterval(long ms)` (default `30_000` or `-Dascent.profile.autosave.ms`), `getAutoSaveIntervalMs()`.
  - `autoSaveTick` saves dirty/online-member profiles at most once per interval; throttled; logs failures and keeps dirty on failure.
- New: `switchProfile(SkyblockPlayer, UUID) -> boolean` (flushes old active profile first, then `player.setActiveProfile`).
- New: `deleteProfile(UUID) -> boolean` (removes registry/player maps, calls `ProfileStore.deleteProfile`, handles tombstone/island).
- `unloadProfileForPlayer` flushes dirty profile before removal, detaches disconnected `ProfilePlayer`, removes only matching instance from map.

### SkyblockProfile
- `postLoad()` null-safe repairs: id/name, `profilePlayers`, `uniqueMinionsCrafted` default cobble gen, `minionSlots`/`minionsCrafted`, collections/recipes/bankTransactions, finite/non-negative bank fields, calls `ProfileStore.repairPlayerFields` for each member.
- `generateIsland()` synchronized, logs via SLF4J, resets `islandLoaded` on island lookup failure (no `System.out`).
- Null/type guards in constructor, `getPlayer`, `updateCollection`, `claimInterest`, `registerMinionCraft`.

### SkyblockDataHandler
- `load(Document)` synchronized: resets missing keys to defaults, accepts only String payloads (wrong type -> warn + default), catches Gson errors per key with warn + default, resets null deserialized values.
- `save()` synchronized: always emits all `Data.keys()` (default fallback if a datapoint serialization fails, warn/error); null owner/id safe.
- `syncFromPlayer` / `syncToPlayer` synchronized with per-datapoint try/catch warn (one corrupt key cannot fail whole save/load).
- Lambdas guard null maps/lists/objects (stats/skills/inventory/armor/bank/level/hotm), inventory restore limited to inventory array length.

## Main agent integration points (not in my ownership)
1. `Main.initCore()`: call `ProfileManager.startAutoSave();` (after `Ascent.initialize()`/server init; uses Minestom scheduler, daemon fallback headless). `Main.shutdown()`: call `ProfileManager.stopAutoSave();` before `ProfileManager.saveAllProfiles();` (saveAll already batch + logs).
2. `GUIProfileSelect` switch click: replace manual save + `sp.setActiveProfile(profile.profileID)` with `ProfileManager.switchProfile(sp, profile.profileID);`.
3. `GUIProfileSelect` delete click: replace `SkyblockRepository.deleteProfile` + `getPlayerProfiles().remove` + `ProfileManager.profiles.remove` with `ProfileManager.deleteProfile(profile.profileID);` (helper deletes island row too and tombstones against autosave resurrection).
4. `WipeSbCommand`: replace registry remove + `SkyblockRepository.deleteProfile(profileID)` + `IslandDatabase.deleteIsland(profileID)` with `ProfileManager.deleteProfile(profileID)` (or at least `ProfileStore.deleteProfile`) to stay consistent with tombstones/autosave.
5. `ProfilePlayer` owner note: `ProfilePlayer.postLoad()` calls `ensureLevelStatRewards` which persists `ProfilePlayer.stats` into STATS datapoint; do NOT call it during DB load before `syncToPlayer` populates stats (would clobber saved stats). Persistence loader already repairs fields via `ProfileStore.repairPlayerFields` instead.
6. Existing call sites that call `ProfileManager.saveProfile` remain synchronous/durable (transfers/disconnect/bank). For frequent non-critical gameplay mutations use `ProfileManager.markDirty(profileID)` so throttled auto-save handles them.
7. Legacy `SkyblockPersistence.java`: now unused; remove or delegate to `ProfileStore` to avoid leaving an unguarded alternate path.

## Probe
Headless probe compiled/run on temp SQLite (80 checks passed): round-trip fields+members+datapoints+level, legacy integer/string/malformed docs, invalid member UUID, corrupt member doc, invalid row UUID, corrupt JSON row, mismatched `_id`, missing profile null, concurrent saves/batch saves, delete tombstone anti-resurrection, auto-save throttle, SQLite `PRAGMA integrity_check`.
Run:
```
./gradlew :core-skyblock:compileTestJava
java -cp "core-skyblock/build/classes/java/main;core-skyblock/build/classes/java/test;server/build/libs/JustEnoughHypixelServer.jar" fun.ascent.skyblock.player.profiles.ProfilePersistenceProbe
```
(On Windows use `;` classpath separator; temp dir auto-cleaned.)
