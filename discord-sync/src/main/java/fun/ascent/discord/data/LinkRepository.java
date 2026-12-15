package fun.ascent.discord.data;

import fun.ascent.database.Database;
import org.bson.Document;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Discord link storage backed by the shared SQLite tables (discord_codes,
 * discord_links, discord_link_history). The Rust bot reads the same tables.
 */
public final class LinkRepository {

    private static final long CODE_TTL_MS = 120_000L;

    private final ExecutorService io = Executors.newVirtualThreadPerTaskExecutor();

    public LinkRepository() {
        Database.connect(Database.defaultPath());
    }

    public CompletableFuture<Outcome<Document>> fetchCode(String code) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                synchronized (Database.class) {
                    try (PreparedStatement ps = Database.connection().prepareStatement(
                            "SELECT discord_id, created_at FROM discord_codes " +
                                    "WHERE code = ? AND used = 0 AND created_at >= ?")) {
                        ps.setString(1, code);
                        ps.setLong(2, System.currentTimeMillis() - CODE_TTL_MS);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) return Outcome.fail("not_found");
                            Document doc = new Document("code", code)
                                    .append("discordId", rs.getString(1))
                                    .append("createdAt", rs.getLong(2));
                            return Outcome.ok(doc);
                        }
                    }
                }
            } catch (SQLException e) {
                return Outcome.fail("db_error");
            }
        }, io);
    }

    public CompletableFuture<Boolean> isLinked(String ign) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                synchronized (Database.class) {
                    try (PreparedStatement ps = Database.connection().prepareStatement(
                            "SELECT 1 FROM discord_links WHERE is_verified = 1 AND minecraft_name_lower = ? LIMIT 1")) {
                        ps.setString(1, ign.toLowerCase());
                        try (ResultSet rs = ps.executeQuery()) {
                            return rs.next();
                        }
                    }
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to check link for " + ign, e);
            }
        }, io);
    }

    public CompletableFuture<Void> consumeAndLink(String code, String ign, String uuid) {
        return CompletableFuture.runAsync(() -> {
            synchronized (Database.class) {
                Connection conn = Database.connection();
                try {
                    conn.setAutoCommit(false);
                    String discordId;
                    long now = System.currentTimeMillis();
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT discord_id, created_at FROM discord_codes " +
                                    "WHERE code = ? AND used = 0 AND created_at >= ?")) {
                        ps.setString(1, code);
                        ps.setLong(2, now - CODE_TTL_MS);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                conn.rollback();
                                return;
                            }
                            discordId = rs.getString(1);
                        }
                    }

                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE discord_codes SET used = 1, used_by = ?, used_at = ? WHERE code = ?")) {
                        ps.setString(1, ign);
                        ps.setLong(2, now);
                        ps.setString(3, code);
                        ps.executeUpdate();
                    }

                    String ignLower = ign.toLowerCase();

                    // Release any other current/past owner of this Minecraft name.
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE discord_links SET is_verified = 0, unlinked_at = ?, " +
                                    "minecraft_uuid = NULL, minecraft_name_lower = NULL " +
                                    "WHERE minecraft_name_lower = ? AND discord_id <> ?")) {
                        ps.setLong(1, now);
                        ps.setString(2, ignLower);
                        ps.setString(3, discordId);
                        ps.executeUpdate();
                    }

                    // Upsert the Discord account's current link.
                    try (PreparedStatement ps = conn.prepareStatement("""
                            INSERT INTO discord_links(
                                discord_id, minecraft_uuid, minecraft_ign, minecraft_name_lower,
                                is_verified, linked_at, last_verified, unlinked_at, nickname_synced_at
                            ) VALUES(?, ?, ?, ?, 1, ?, ?, NULL, NULL)
                            ON CONFLICT(discord_id) DO UPDATE SET
                                minecraft_uuid = excluded.minecraft_uuid,
                                minecraft_ign = excluded.minecraft_ign,
                                minecraft_name_lower = excluded.minecraft_name_lower,
                                is_verified = 1,
                                linked_at = excluded.linked_at,
                                last_verified = excluded.last_verified,
                                unlinked_at = NULL,
                                nickname_synced_at = NULL
                            """)) {
                        ps.setString(1, discordId);
                        ps.setString(2, uuid);
                        ps.setString(3, ign);
                        ps.setString(4, ignLower);
                        ps.setLong(5, now);
                        ps.setLong(6, now);
                        ps.executeUpdate();
                    }

                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO discord_link_history(discord_id, minecraft_ign, linked_at, status) VALUES(?, ?, ?, 'active')")) {
                        ps.setString(1, discordId);
                        ps.setString(2, ign);
                        ps.setLong(3, now);
                        ps.executeUpdate();
                    }

                    conn.commit();
                } catch (SQLException e) {
                    try {
                        conn.rollback();
                    } catch (SQLException ignored) {
                    }
                    throw new IllegalStateException("Failed to consume code " + code, e);
                } finally {
                    try {
                        conn.setAutoCommit(true);
                    } catch (SQLException ignored) {
                    }
                }
            }
        }, io);
    }

    public CompletableFuture<Boolean> unlink(String ign) {
        return CompletableFuture.supplyAsync(() -> {
            synchronized (Database.class) {
                try (PreparedStatement ps = Database.connection().prepareStatement(
                        "UPDATE discord_links SET is_verified = 0, unlinked_at = ?, " +
                                "minecraft_uuid = NULL, minecraft_name_lower = NULL " +
                                "WHERE is_verified = 1 AND minecraft_name_lower = ?")) {
                    ps.setLong(1, System.currentTimeMillis());
                    ps.setString(2, ign.toLowerCase());
                    return ps.executeUpdate() > 0;
                } catch (SQLException e) {
                    throw new IllegalStateException("Failed to unlink " + ign, e);
                }
            }
        }, io);
    }

    public CompletableFuture<List<Document>> historyByIGN(String ign) {
        return CompletableFuture.supplyAsync(() -> {
            List<Document> out = new ArrayList<>();
            synchronized (Database.class) {
                try (PreparedStatement ps = Database.connection().prepareStatement(
                        "SELECT * FROM discord_links WHERE minecraft_ign = ? COLLATE NOCASE")) {
                    ps.setString(1, ign);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) out.add(readLink(rs));
                    }
                } catch (SQLException e) {
                    throw new IllegalStateException("Failed to read history for " + ign, e);
                }
            }
            return out;
        }, io);
    }

    public CompletableFuture<List<Document>> historyByDiscordId(String discordId) {
        return CompletableFuture.supplyAsync(() -> {
            List<Document> out = new ArrayList<>();
            synchronized (Database.class) {
                try (PreparedStatement ps = Database.connection().prepareStatement(
                        "SELECT * FROM discord_links WHERE discord_id = ?")) {
                    ps.setString(1, discordId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) out.add(readLink(rs));
                    }
                } catch (SQLException e) {
                    throw new IllegalStateException("Failed to read history for " + discordId, e);
                }
            }
            return out;
        }, io);
    }

    private static Document readLink(ResultSet rs) throws SQLException {
        return new Document("discordId", rs.getString("discord_id"))
                .append("minecraftUUID", rs.getString("minecraft_uuid"))
                .append("minecraftIGN", rs.getString("minecraft_ign"))
                .append("minecraftNameLower", rs.getString("minecraft_name_lower"))
                .append("isVerified", rs.getInt("is_verified") == 1)
                .append("linkedAt", rs.getLong("linked_at"))
                .append("lastVerified", rs.getLong("last_verified"));
    }

    public static void main(String[] args) {
        // tiny smoke test entry: java ... LinkRepository <dbPath>
        if (args.length > 0) Database.connect(args[0]);
        System.out.println("LinkRepository uses " + UUID.randomUUID());
    }
}
