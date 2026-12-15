package fun.ascent.skyblock.island.data;

import fun.ascent.database.Database;
import org.bson.Document;
import org.bson.types.Binary;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

/**
 * Island persistence: Polar world bytes in a BLOB column, metadata as Extended JSON.
 */
public class IslandDatabase {

    private IslandDatabase() {
    }

    public static void saveIsland(UUID islandId, byte[] data, int version, List<Document> minions, List<Document> npcs) {
        Document meta = new Document()
                .append("version", version)
                .append("minions", minions)
                .append("npcs", npcs)
                .append("lastSaved", System.currentTimeMillis());
        try (PreparedStatement ps = Database.connection().prepareStatement(
                "INSERT INTO islands(island_id, data, meta_json, last_saved) VALUES(?, ?, ?, ?) " +
                        "ON CONFLICT(island_id) DO UPDATE SET data = excluded.data, meta_json = excluded.meta_json, last_saved = excluded.last_saved")) {
            ps.setString(1, islandId.toString());
            ps.setBytes(2, data);
            ps.setString(3, Database.toJson(meta));
            ps.setLong(4, System.currentTimeMillis());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to save island " + islandId, e);
        }
    }

    public static Document getIsland(UUID islandId) {
        try (PreparedStatement ps = Database.connection().prepareStatement(
                "SELECT data, meta_json FROM islands WHERE island_id = ?")) {
            ps.setString(1, islandId.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Document meta = Database.fromJson(rs.getString(2));
                meta.put("_id", islandId.toString());
                meta.put("data", new Binary(rs.getBytes(1)));
                return meta;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load island " + islandId, e);
        }
    }

    public static boolean exists(UUID islandId) {
        try (PreparedStatement ps = Database.connection().prepareStatement(
                "SELECT 1 FROM islands WHERE island_id = ?")) {
            ps.setString(1, islandId.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to check island " + islandId, e);
        }
    }

    public static void deleteIsland(UUID islandId) {
        try (PreparedStatement ps = Database.connection().prepareStatement(
                "DELETE FROM islands WHERE island_id = ?")) {
            ps.setString(1, islandId.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to delete island " + islandId, e);
        }
    }
}
