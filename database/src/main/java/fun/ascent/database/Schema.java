package fun.ascent.database;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Schema for the hand-tuned tables (islands, worlds, discord links).
 * Keep this idempotent: every server role calls it on startup.
 */
public final class Schema {

    private Schema() {
    }

    public static void create(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS worlds (
                        id TEXT PRIMARY KEY,
                        data BLOB NOT NULL,
                        updated_at INTEGER NOT NULL
                    )
                    """);

            st.execute("""
                    CREATE TABLE IF NOT EXISTS islands (
                        island_id TEXT PRIMARY KEY,
                        data BLOB NOT NULL,
                        meta_json TEXT NOT NULL,
                        last_saved INTEGER NOT NULL
                    )
                    """);

            st.execute("""
                    CREATE TABLE IF NOT EXISTS discord_codes (
                        code TEXT PRIMARY KEY,
                        discord_id TEXT NOT NULL,
                        used INTEGER NOT NULL DEFAULT 0,
                        used_by TEXT,
                        used_at INTEGER,
                        created_at INTEGER NOT NULL
                    )
                    """);

            st.execute("""
                    CREATE TABLE IF NOT EXISTS discord_links (
                        discord_id TEXT PRIMARY KEY,
                        minecraft_uuid TEXT UNIQUE,
                        minecraft_ign TEXT,
                        minecraft_name_lower TEXT UNIQUE,
                        is_verified INTEGER NOT NULL DEFAULT 0,
                        linked_at INTEGER,
                        last_verified INTEGER,
                        unlinked_at INTEGER,
                        nickname_synced_at INTEGER
                    )
                    """);
            st.execute("CREATE INDEX IF NOT EXISTS idx_discord_links_ign ON discord_links(minecraft_ign)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_discord_links_lower ON discord_links(minecraft_name_lower)");

            st.execute("""
                    CREATE TABLE IF NOT EXISTS discord_link_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        discord_id TEXT NOT NULL,
                        minecraft_ign TEXT,
                        linked_at INTEGER,
                        status TEXT
                    )
                    """);
            st.execute("CREATE INDEX IF NOT EXISTS idx_discord_history_discord ON discord_link_history(discord_id)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_discord_history_ign ON discord_link_history(minecraft_ign)");
        }
    }
}
