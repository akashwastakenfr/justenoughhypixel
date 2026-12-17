package fun.ascent.skyblock.player.profiles;

import fun.ascent.database.Database;
import fun.ascent.database.SkyblockRepository;
import fun.ascent.skyblock.data.SkyblockDataHandler;
import fun.ascent.skyblock.data.impl.DatapointDouble;
import fun.ascent.skyblock.data.impl.DatapointMapDouble;
import fun.ascent.skyblock.data.impl.DatapointObject;
import fun.ascent.skyblock.player.level.SkyblockLevel;
import org.bson.Document;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Headless probe for profile persistence hardening. Uses a throwaway SQLite file.
 *
 * <pre>
 *   gradlew :core-skyblock:compileTestJava
 *   java -cp "core-skyblock/build/classes/java/main;core-skyblock/build/classes/java/test;server/build/libs/JustEnoughHypixelServer.jar" \
 *        fun.ascent.skyblock.player.profiles.ProfilePersistenceProbe
 * </pre>
 */
public final class ProfilePersistenceProbe {

    private static int passed;

    private ProfilePersistenceProbe() {
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ascent-profile-probe-");
        Database.connect(dir.resolve("probe.db").toString());
        try {
            roundTrip();
            corruptDocuments();
            missingAndInvalidRows();
            concurrentSaves();
            deleteTombstone();
            throttledAutoSave();
            integrityCheck();
            System.out.println("PROBE OK (" + passed + " checks) tempDir=" + dir);
        } finally {
            Database.close();
            try (var stream = Files.walk(dir)) {
                stream.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (Exception ignored) {
                        // temp cleanup best effort
                    }
                });
            }
        }
    }

    private static void roundTrip() throws Exception {
        UUID memberId = UUID.randomUUID();
        SkyblockProfile profile = new SkyblockProfile(new ArrayList<>());
        profile.profileID = UUID.randomUUID();
        profile.profileName = "ProbeProfile";
        profile.unlockedCollections.put("WHEAT", 1234);
        profile.unlockedRecipes.add("RECIPE_A");
        profile.unlockedRecipes.add("RECIPE_B");
        profile.uniqueMinionsCrafted.add("COBBLESTONE_GENERATOR_1");
        profile.uniqueMinionsCrafted.add("WHEAT_GENERATOR_3");
        profile.bankCoins = 987654.25;
        profile.bankLimit = 1000000.0;
        profile.lastClaimedInterestMonth = 77L;
        profile.bankTransactions.add(new SkyblockProfile.BankTransaction(
                123456L, 42.5, "Tester", "DEPOSIT"));

        ProfilePlayer pp = new ProfilePlayer(profile.profileID, memberId);
        SkyblockDataHandler handler = pp.getDataHandler();
        handler.get(SkyblockDataHandler.Data.COINS, DatapointDouble.class).setValue(456.75);
        Map<String, Double> stats = new HashMap<>();
        stats.put("health", 150.0);
        stats.put("strength", 25.0);
        handler.get(SkyblockDataHandler.Data.STATS, DatapointMapDouble.class).setValue(stats);
        SkyblockLevel level = new SkyblockLevel();
        level.curLevel = 7;
        level.xp = 712;
        DatapointObject levelDp = handler.get(SkyblockDataHandler.Data.LEVEL, DatapointObject.class);
        levelDp.setValue(level);
        profile.profilePlayers.add(pp);

        check(ProfileStore.saveProfile(profile), "round-trip save succeeds");

        SkyblockProfile loaded = ProfileStore.loadProfile(profile.profileID);
        check(loaded != null, "round-trip profile loads");
        check("ProbeProfile".equals(loaded.profileName), "name persisted");
        check(loaded.unlockedCollections.get("WHEAT") == 1234, "collections persisted");
        check(loaded.unlockedRecipes.contains("RECIPE_A") && loaded.unlockedRecipes.contains("RECIPE_B"), "recipes persisted");
        check(loaded.uniqueMinionsCrafted.size() == 2 && loaded.minionsCrafted == 2, "unique minions persisted");
        check(Math.abs(loaded.bankCoins - 987654.25) < 1e-6, "bank coins persisted");
        check(Math.abs(loaded.bankLimit - 1000000.0) < 1e-6, "bank limit persisted");
        check(loaded.lastClaimedInterestMonth == 77L, "interest month persisted");
        check(loaded.bankTransactions.size() == 1
                && Math.abs(loaded.bankTransactions.get(0).amount() - 42.5) < 1e-6, "bank transactions persisted");
        check(loaded.profilePlayers.size() == 1, "member persisted");
        ProfilePlayer loadedPp = loaded.profilePlayers.get(0);
        check(memberId.equals(loadedPp.playerUUID), "member uuid persisted");
        check(loadedPp.level != null && loadedPp.level.curLevel == 7, "ProfilePlayer.level restored from datapoint");
        check(Math.abs(((DatapointDouble) loadedPp.getDataHandler()
                .get(SkyblockDataHandler.Data.COINS)).getValue() - 456.75) < 1e-6, "coins datapoint restored");
        @SuppressWarnings("unchecked")
        Map<String, Double> loadedStats = ((DatapointMapDouble) loadedPp.getDataHandler()
                .get(SkyblockDataHandler.Data.STATS)).getValue();
        check(loadedStats != null && Math.abs(loadedStats.getOrDefault("health", 0.0) - 150.0) < 1e-6
                && Math.abs(loadedStats.getOrDefault("strength", 0.0) - 25.0) < 1e-6, "stats datapoint restored");
        check(loaded.island != null, "island reference generated on load");
    }

    private static void corruptDocuments() throws Exception {
        UUID profileId = UUID.randomUUID();
        UUID validMember = UUID.randomUUID();
        UUID damagedMember = UUID.randomUUID();

        Document doc = new Document();
        doc.put("name", null);
        doc.put("minion_slots", "not-a-number");
        doc.put("minions_crafted", -5);
        doc.put("unique_minions_crafted", List.of("COBBLESTONE_GENERATOR_1", 7));
        doc.put("bank_coins", 1234); // legacy integer instead of double
        doc.put("bank_limit", -1.0);
        doc.put("last_claimed_interest_month", "42");
        Document collections = new Document("WHEAT", 12).append("BAD_COLLECTION", "oops");
        doc.put("collections", collections);
        doc.put("recipes", List.of("R1", 5, "R2"));
        List<Document> txDocs = new ArrayList<>();
        txDocs.add(new Document("timestamp", 99).append("amount", 5).append("originator", null).append("type", 7));
        doc.put("bank_transactions", txDocs);

        Document members = new Document();
        members.put("not-a-uuid", new Document("coins", "whatever"));
        members.put(validMember.toString(), new Document("coins", "{broken json")
                .append("level", 12345)
                .append("stats", 42));
        members.put(damagedMember.toString(), "not-a-document");
        doc.put("members", members);

        SkyblockRepository.saveProfile(profileId, doc);
        SkyblockProfile loaded = ProfileStore.loadProfile(profileId);
        check(loaded != null, "corrupt/legacy profile still loads");
        check(loaded.profileName != null && !loaded.profileName.isBlank(), "missing name repaired");
        check(loaded.bankCoins == 1234.0, "legacy integer bank_coins accepted");
        check(loaded.bankLimit == 50_000_000.0, "invalid bank_limit repaired");
        check(loaded.lastClaimedInterestMonth == 42L, "string long accepted");
        check(loaded.unlockedCollections.get("WHEAT") == 12, "valid collection kept");
        check(!loaded.unlockedCollections.containsKey("BAD_COLLECTION"), "invalid collection skipped");
        check(loaded.unlockedRecipes.contains("R1") && loaded.unlockedRecipes.contains("R2")
                && loaded.unlockedRecipes.size() == 2, "invalid recipe entries skipped");
        check(loaded.bankTransactions.size() == 1 && loaded.bankTransactions.get(0).timestamp() == 99L
                && loaded.bankTransactions.get(0).originator().isEmpty(), "legacy transaction parsed");
        check(loaded.profilePlayers.size() == 2, "invalid member UUID skipped, valid+damaged kept");
        ProfilePlayer damaged = loaded.profilePlayers.stream()
                .filter(p -> damagedMember.equals(p.playerUUID)).findFirst().orElse(null);
        check(damaged != null, "member with corrupt member document kept with defaults");
        ProfilePlayer valid = loaded.profilePlayers.stream()
                .filter(p -> validMember.equals(p.playerUUID)).findFirst().orElse(null);
        check(valid != null && ((DatapointDouble) valid.getDataHandler()
                .get(SkyblockDataHandler.Data.COINS)).getValue() == 0.0, "malformed datapoint reset to default");
        check(valid.level != null && valid.level.curLevel == 0, "malformed level reset to default");

        // Data handler: missing keys, wrong types, malformed JSON must not abort save.
        SkyblockDataHandler handler = new SkyblockDataHandler(UUID.randomUUID(), UUID.randomUUID());
        Document broken = new Document("coins", "{not json").append("inventory", 123)
                .append("stats", "not-json-root");
        handler.load(broken);
        Document saved = handler.save();
        for (SkyblockDataHandler.Data data : SkyblockDataHandler.Data.values()) {
            check(saved.containsKey(data.getKey()), "save contains default key " + data.getKey());
        }
        check(((DatapointDouble) handler.get(SkyblockDataHandler.Data.COINS)).getValue() == 0.0,
                "broken handler datapoint reset");
    }

    private static void missingAndInvalidRows() throws Exception {
        check(ProfileStore.loadProfile(UUID.randomUUID()) == null, "missing profile returns null");

        UUID playerId = UUID.randomUUID();
        UUID validProfile = UUID.randomUUID();
        Document good = new Document("name", "ValidRow").append("members",
                new Document(playerId.toString(), new Document("coins", "1.0")));
        Database.put(ProfileStore.COLLECTION, validProfile.toString(), good);

        Document badIdDoc = new Document("name", "BadId").append("members",
                new Document(playerId.toString(), new Document()));
        synchronized (Database.class) {
            try (PreparedStatement ps = Database.connection().prepareStatement(
                    "INSERT INTO documents(collection, id, json) VALUES(?, ?, ?)")) {
                ps.setString(1, ProfileStore.COLLECTION);
                ps.setString(2, "not-a-uuid");
                ps.setString(3, Database.toJson(badIdDoc));
                ps.executeUpdate();
            }
            try (PreparedStatement ps = Database.connection().prepareStatement(
                    "INSERT INTO documents(collection, id, json) VALUES(?, ?, ?)")) {
                ps.setString(1, ProfileStore.COLLECTION);
                ps.setString(2, UUID.randomUUID().toString());
                ps.setString(3, "{corrupt json");
                ps.executeUpdate();
            }
            // Valid row id but corrupt embedded _id must be normalized from row id.
            UUID mismatchId = UUID.randomUUID();
            Document mismatch = new Document("_id", "bad-embedded-id").append("name", "Mismatch")
                    .append("members", new Document(playerId.toString(), new Document()));
            try (PreparedStatement ps = Database.connection().prepareStatement(
                    "INSERT INTO documents(collection, id, json) VALUES(?, ?, ?)")) {
                ps.setString(1, ProfileStore.COLLECTION);
                ps.setString(2, mismatchId.toString());
                ps.setString(3, Database.toJson(mismatch));
                ps.executeUpdate();
            }
            try (PreparedStatement ps = Database.connection().prepareStatement(
                    "SELECT json FROM documents WHERE collection = ? AND id = ?")) {
                ps.setString(1, ProfileStore.COLLECTION);
                ps.setString(2, mismatchId.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    check(rs.next(), "mismatch row inserted");
                }
            }
        }

        List<Document> rows = ProfileStore.listProfileDocumentsForPlayer(playerId);
        List<String> ids = rows.stream().map(d -> d.getString("_id")).toList();
        check(ids.contains(validProfile.toString()), "valid profile row listed");
        check(!ids.contains("not-a-uuid"), "invalid UUID row skipped");
        check(ids.size() == 2, "corrupt JSON row skipped and mismatch row normalized");
    }

    private static void concurrentSaves() throws Exception {
        int threads = 8;
        List<SkyblockProfile> profiles = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            SkyblockProfile p = new SkyblockProfile(new ArrayList<>());
            p.profileID = UUID.randomUUID();
            p.profileName = "Concurrent-" + i;
            p.profilePlayers = new ArrayList<>();
            ProfilePlayer pp = new ProfilePlayer(p.profileID, UUID.randomUUID());
            pp.getDataHandler().get(SkyblockDataHandler.Data.COINS, DatapointDouble.class).setValue((double) i);
            p.profilePlayers.add(pp);
            profiles.add(p);
        }
        SkyblockProfile shared = profiles.get(0);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        List<java.util.concurrent.Future<?>> futures = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            final int index = t;
            futures.add(pool.submit(() -> {
                try {
                    start.await();
                    SkyblockProfile own = profiles.get(index);
                    for (int i = 0; i < 6; i++) {
                        if (!ProfileStore.saveProfile(own)) {
                            throw new AssertionError("concurrent saveProfile returned false for " + own.profileID);
                        }
                        ProfileStore.saveProfile(shared);
                        if (i % 3 == 0) {
                            ProfileStore.saveProfiles(profiles);
                        }
                    }
                } catch (Throwable error) {
                    failure.compareAndSet(null, error);
                }
            }));
        }
        start.countDown();
        for (java.util.concurrent.Future<?> future : futures) future.get(60, TimeUnit.SECONDS);
        pool.shutdownNow();
        check(failure.get() == null, "concurrent saves did not throw: " + failure.get());
        SkyblockProfile reloaded = ProfileStore.loadProfile(shared.profileID);
        check(reloaded != null && "Concurrent-0".equals(reloaded.profileName), "shared profile readable after races");
        for (SkyblockProfile p : profiles) {
            check(Database.exists(ProfileStore.COLLECTION, p.profileID.toString()), "profile row exists " + p.profileID);
        }
    }

    private static void deleteTombstone() throws Exception {
        SkyblockProfile profile = new SkyblockProfile(new ArrayList<>());
        profile.profileID = UUID.randomUUID();
        profile.profileName = "ToDelete";
        check(ProfileStore.saveProfile(profile), "delete target saved");
        check(ProfileStore.deleteProfile(profile.profileID), "delete removes profile row");
        check(ProfileStore.loadProfile(profile.profileID) == null, "deleted profile not loadable");
        check(!ProfileStore.saveProfile(profile), "stale save refused after delete tombstone");
        check(ProfileStore.loadProfile(profile.profileID) == null, "deleted profile not resurrected");
        check(!ProfileStore.isDeleted(UUID.randomUUID()), "unrelated id not tombstoned");
    }

    private static void throttledAutoSave() throws Exception {
        SkyblockProfile profile = new SkyblockProfile(new ArrayList<>());
        profile.profileID = UUID.randomUUID();
        profile.profileName = "AutoSave";
        ProfileManager.profiles.put(profile.profileID, profile);
        try {
            ProfileManager.setAutoSaveInterval(60_000L);
            check(ProfileManager.flushProfile(profile.profileID), "explicit save succeeds");
            ProfileManager.markDirty(profile.profileID);
            long lastUpdated = lastUpdated(profile.profileID);
            Thread.sleep(15L);
            check(ProfileManager.autoSaveTick() == 0, "auto-save throttled right after explicit save");
            check(lastUpdated(profile.profileID) == lastUpdated, "throttle did not rewrite row");
            ProfileManager.setAutoSaveInterval(0L);
            check(ProfileManager.autoSaveTick() == 1, "auto-save runs once throttle expires");
            check(lastUpdated(profile.profileID) > lastUpdated, "auto-save persisted updated row");
            check(ProfileManager.autoSaveTick() == 0, "clean profile not re-saved without dirty/online member");
            ProfileManager.markDirty(profile.profileID);
            check(ProfileManager.autoSaveTick() == 1, "dirty profile re-saved");
            ProfileManager.saveAllProfiles();
            check(ProfileStore.loadProfile(profile.profileID) != null, "saveAllProfiles preserves profile");
        } finally {
            ProfileManager.profiles.remove(profile.profileID);
            ProfileManager.setAutoSaveInterval(30_000L);
        }
    }

    private static long lastUpdated(UUID profileId) throws Exception {
        synchronized (Database.class) {
            try (PreparedStatement ps = Database.connection().prepareStatement(
                    "SELECT json FROM documents WHERE collection = ? AND id = ?")) {
                ps.setString(1, ProfileStore.COLLECTION);
                ps.setString(2, profileId.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return -1L;
                    return Document.parse(rs.getString(1)).getLong("lastUpdated");
                }
            }
        }
    }

    private static void integrityCheck() throws Exception {
        try (Statement st = Database.connection().createStatement();
             ResultSet rs = st.executeQuery("PRAGMA integrity_check")) {
            check(rs.next() && "ok".equalsIgnoreCase(rs.getString(1)), "SQLite integrity_check ok");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("PROBE FAILED: " + message);
        }
        passed++;
        System.out.println("PASS: " + message);
    }
}
