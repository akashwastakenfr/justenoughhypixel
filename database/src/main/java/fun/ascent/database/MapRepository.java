package fun.ascent.database;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Binary world storage in the dedicated SQLite "worlds" table.
 */
public final class MapRepository {

    private MapRepository() {
    }

    public static void saveWorld(String id, byte[] data) {
        try (PreparedStatement ps = Database.connection().prepareStatement(
                "INSERT INTO worlds(id, data, updated_at) VALUES(?, ?, ?) " +
                        "ON CONFLICT(id) DO UPDATE SET data = excluded.data, updated_at = excluded.updated_at")) {
            ps.setString(1, id);
            ps.setBytes(2, data);
            ps.setLong(3, System.currentTimeMillis());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to save world " + id, e);
        }
    }

    public static byte[] loadWorld(String id) {
        try (PreparedStatement ps = Database.connection().prepareStatement(
                "SELECT data FROM worlds WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBytes(1) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load world " + id, e);
        }
    }

    public static boolean exists(String id) {
        try (PreparedStatement ps = Database.connection().prepareStatement(
                "SELECT 1 FROM worlds WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to check world " + id, e);
        }
    }

    public static void deleteWorld(String id) {
        try (PreparedStatement ps = Database.connection().prepareStatement(
                "DELETE FROM worlds WHERE id = ?")) {
            ps.setString(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to delete world " + id, e);
        }
    }
}
