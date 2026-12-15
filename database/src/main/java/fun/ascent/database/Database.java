package fun.ascent.database;

import org.bson.Document;
import org.bson.json.JsonMode;
import org.bson.json.JsonWriterSettings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * SQLite-backed document store.
 *
 * <p>All gameplay collections live in a single {@code documents} table keyed by
 * (collection, id). Hot binary data (islands, worlds) and the Discord link
 * tables use dedicated tables in {@link fun.ascent.database.schema.Schema}.
 *
 * <p>The JVM holds one WAL connection. Access is serialized inside the process;
 * across processes SQLite's WAL + busy_timeout handle the short write locks.
 */
public final class Database {

    private static final JsonWriterSettings EXTENDED_JSON =
            JsonWriterSettings.builder().outputMode(JsonMode.EXTENDED).build();

    private static Connection connection;
    private static String databasePath;

    private Database() {
    }

    public static synchronized void connect(String path) {
        if (connection != null) {
            return;
        }
        try {
            // Load explicitly: shadow jars can drop JDBC service entries when
            // multiple drivers register META-INF/services/java.sql.Driver.
            Class.forName("org.sqlite.JDBC");
            databasePath = path == null || path.isBlank() ? "data/justenoughhypixel.db" : path;
            Path file = Path.of(databasePath).toAbsolutePath();
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }

            connection = DriverManager.getConnection("jdbc:sqlite:" + file);
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA journal_mode=WAL");
                st.execute("PRAGMA synchronous=NORMAL");
                st.execute("PRAGMA busy_timeout=5000");
                st.execute("PRAGMA foreign_keys=ON");
                st.execute("PRAGMA temp_store=MEMORY");
                st.execute("PRAGMA cache_size=-8000");
                st.execute("""
                        CREATE TABLE IF NOT EXISTS documents (
                            collection TEXT NOT NULL,
                            id TEXT NOT NULL,
                            json TEXT NOT NULL,
                            PRIMARY KEY (collection, id)
                        ) WITHOUT ROWID
                        """);
            }
            Schema.create(connection);
            System.out.println("[Database] SQLite ready at " + file);
        } catch (SQLException | IOException | ClassNotFoundException e) {
            throw new IllegalStateException("Could not open SQLite database at " + path, e);
        }
    }

    public static synchronized boolean isInitialized() {
        return connection != null;
    }

    public static synchronized void close() {
        if (connection == null) return;
        try {
            connection.close();
        } catch (SQLException ignored) {
        } finally {
            connection = null;
        }
    }

    public static synchronized Connection connection() {
        if (connection == null) {
            throw new IllegalStateException("Database not initialized. Call Database.connect() first.");
        }
        return connection;
    }

    public static String defaultPath() {
        String env = System.getenv("SQLITE_PATH");
        return env == null || env.isBlank() ? "data/justenoughhypixel.db" : env;
    }

    public static String toJson(Document document) {
        return document.toJson(EXTENDED_JSON);
    }

    public static Document fromJson(String json) {
        return Document.parse(json);
    }

    // ------------------------------------------------------------------
    // Document collection operations
    // ------------------------------------------------------------------

    public static synchronized Document get(String collection, String id) {
        if (id == null) return null;
        try (PreparedStatement ps = connection().prepareStatement(
                "SELECT json FROM documents WHERE collection = ? AND id = ?")) {
            ps.setString(1, collection);
            ps.setString(2, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return Document.parse(rs.getString(1));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load " + collection + "/" + id, e);
        }
    }

    public static synchronized boolean exists(String collection, String id) {
        if (id == null) return false;
        try (PreparedStatement ps = connection().prepareStatement(
                "SELECT 1 FROM documents WHERE collection = ? AND id = ?")) {
            ps.setString(1, collection);
            ps.setString(2, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to check " + collection + "/" + id, e);
        }
    }

    public static synchronized void put(String collection, String id, Document document) {
        putRaw(connection, collection, id, document);
    }

    static void putRaw(Connection conn, String collection, String id, Document document) {
        if (id == null) throw new IllegalArgumentException("Document id cannot be null");
        document.put("_id", id);
        String json = document.toJson(EXTENDED_JSON);
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO documents(collection, id, json) VALUES(?, ?, ?) " +
                        "ON CONFLICT(collection, id) DO UPDATE SET json = excluded.json")) {
            ps.setString(1, collection);
            ps.setString(2, id);
            ps.setString(3, json);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to save " + collection + "/" + id, e);
        }
    }

    /**
     * Writes many documents in one SQLite transaction. Used when seeding the
     * item cache (thousands of rows) so startup does not do one fsync per item.
     */
    public static synchronized void putAll(String collection, java.util.Map<String, Document> documents) {
        if (documents == null || documents.isEmpty()) return;
        Connection conn = connection();
        boolean previousAutoCommit = true;
        try {
            previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            for (java.util.Map.Entry<String, Document> entry : documents.entrySet()) {
                putRaw(conn, collection, entry.getKey(), entry.getValue());
            }
            conn.commit();
        } catch (SQLException e) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
            throw new IllegalStateException("Failed to batch-save " + collection, e);
        } finally {
            try {
                conn.setAutoCommit(previousAutoCommit);
            } catch (SQLException ignored) {
            }
        }
    }

    public static synchronized boolean delete(String collection, String id) {
        if (id == null) return false;
        try (PreparedStatement ps = connection().prepareStatement(
                "DELETE FROM documents WHERE collection = ? AND id = ?")) {
            ps.setString(1, collection);
            ps.setString(2, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to delete " + collection + "/" + id, e);
        }
    }

    public static synchronized int deleteWhere(String collection, Predicate<Document> filter) {
        int deleted = 0;
        for (Document doc : all(collection)) {
            if (filter.test(doc)) {
                String id = doc.getString("_id");
                if (delete(collection, id)) deleted++;
            }
        }
        return deleted;
    }

    public static synchronized void deleteAll(String collection) {
        try (PreparedStatement ps = connection().prepareStatement(
                "DELETE FROM documents WHERE collection = ?")) {
            ps.setString(1, collection);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to clear " + collection, e);
        }
    }

    public static synchronized List<Document> all(String collection) {
        List<Document> out = new ArrayList<>();
        try (PreparedStatement ps = connection().prepareStatement(
                "SELECT json FROM documents WHERE collection = ?")) {
            ps.setString(1, collection);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(Document.parse(rs.getString(1)));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to list " + collection, e);
        }
        return out;
    }

    public static synchronized List<Document> find(String collection, Predicate<Document> filter) {
        List<Document> out = new ArrayList<>();
        for (Document doc : all(collection)) {
            if (filter.test(doc)) out.add(doc);
        }
        return out;
    }

    public static synchronized long count(String collection) {
        try (PreparedStatement ps = connection().prepareStatement(
                "SELECT COUNT(*) FROM documents WHERE collection = ?")) {
            ps.setString(1, collection);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to count " + collection, e);
        }
    }

    /**
     * Atomic read-modify-write of one document. The mutator receives the current
     * document (or null); returning null leaves the row untouched.
     */
    public static synchronized Document update(String collection, String id, Consumer<Document> mutator) {
        Document doc = get(collection, id);
        mutator.accept(doc);
        if (doc != null) put(collection, id, doc);
        return doc;
    }

    public static synchronized Document upsert(String collection, String id, Consumer<Document> mutator) {
        Document doc = get(collection, id);
        if (doc == null) doc = new Document("_id", id);
        mutator.accept(doc);
        put(collection, id, doc);
        return doc;
    }

    public static Document newIdDocument() {
        Document doc = new Document();
        doc.put("_id", UUID.randomUUID().toString());
        return doc;
    }
}
