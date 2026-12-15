package fun.ascent.database;

import org.bson.Document;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Central repository for all player data. Each player is one document in the
 * "players" collection, organized into sections (profile, achievements, etc.).
 */
public final class PlayerRepository {

    private static final String COLLECTION = "players";

    private PlayerRepository() {
    }

    public static Document getPlayerDocument(UUID uuid) {
        return Database.get(COLLECTION, uuid.toString());
    }

    public static void savePlayerDocument(UUID uuid, Document doc) {
        Database.put(COLLECTION, uuid.toString(), doc);
    }

    public static boolean exists(UUID uuid) {
        return Database.exists(COLLECTION, uuid.toString());
    }

    public static boolean delete(UUID uuid) {
        return Database.delete(COLLECTION, uuid.toString());
    }

    public static UUID getUUIDByName(String username) {
        if (username == null) return null;
        for (Document doc : Database.all(COLLECTION)) {
            Document profile = doc.get("profile", Document.class);
            if (profile == null) continue;
            String name = profile.getString("name");
            if (name != null && name.equalsIgnoreCase(username)) {
                return UUID.fromString(doc.getString("_id"));
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Section operations
    // ------------------------------------------------------------------

    public static Document getSection(UUID uuid, String section) {
        Document doc = getPlayerDocument(uuid);
        if (doc == null || section == null) return null;
        Object value = doc.get(section);
        return value instanceof Document d ? d : null;
    }

    public static void setSection(UUID uuid, String section, Document data) {
        Database.upsert(COLLECTION, uuid.toString(), doc -> doc.put(section, data));
    }

    // ------------------------------------------------------------------
    // Field operations (dot-notation supported)
    // ------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    public static <T> T getField(UUID uuid, String field, T defaultValue) {
        Document doc = getPlayerDocument(uuid);
        if (doc == null) return defaultValue;
        Object current = doc;
        for (String part : field.split("\\.")) {
            if (current instanceof Document d) {
                current = d.get(part);
            } else if (current instanceof Map<?, ?> map) {
                current = map.get(part);
            } else {
                return defaultValue;
            }
            if (current == null) return defaultValue;
        }
        return (T) current;
    }

    public static void setField(UUID uuid, String field, Object value) {
        Database.upsert(COLLECTION, uuid.toString(), doc -> setPath(doc, field.split("\\."), 0, value));
    }

    public static void removeField(UUID uuid, String field) {
        Database.update(COLLECTION, uuid.toString(), doc -> {
            if (doc != null) unsetPath(doc, field.split("\\."), 0);
        });
    }

    public static void setFields(UUID uuid, Map<String, Object> fields) {
        Database.upsert(COLLECTION, uuid.toString(), doc -> {
            for (Map.Entry<String, Object> entry : fields.entrySet()) {
                setPath(doc, entry.getKey().split("\\."), 0, entry.getValue());
            }
        });
    }

    public static void incrementField(UUID uuid, String field, Number amount) {
        Database.upsert(COLLECTION, uuid.toString(), doc -> {
            Object current = getPath(doc, field.split("\\."), 0);
            Number base = current instanceof Number n ? n : 0;
            Object result;
            if (base instanceof Double || base instanceof Float || amount instanceof Double || amount instanceof Float) {
                result = base.doubleValue() + amount.doubleValue();
            } else if (base instanceof Long || amount instanceof Long) {
                result = base.longValue() + amount.longValue();
            } else {
                result = base.intValue() + amount.intValue();
            }
            setPath(doc, field.split("\\."), 0, result);
        });
    }

    public static void pushToArray(UUID uuid, String field, Object value) {
        Database.upsert(COLLECTION, uuid.toString(), doc -> {
            Object existing = getPath(doc, field.split("\\."), 0);
            List<Object> list = new ArrayList<>();
            if (existing instanceof List<?> l) list.addAll(l);
            list.add(value);
            setPath(doc, field.split("\\."), 0, list);
        });
    }

    public static void pullFromArray(UUID uuid, String field, Object value) {
        Database.update(COLLECTION, uuid.toString(), doc -> {
            if (doc == null) return;
            Object existing = getPath(doc, field.split("\\."), 0);
            if (existing instanceof List<?> l) {
                List<Object> list = new ArrayList<>(l);
                list.remove(value);
                setPath(doc, field.split("\\."), 0, list);
            }
        });
    }

    public static List<Document> getTopPlayers(String field, int limit) {
        List<Document> docs = new ArrayList<>(Database.all(COLLECTION));
        docs.sort(Comparator.comparingDouble((Document d) -> numericValue(getPath(d, field.split("\\."), 0))).reversed());
        return docs.subList(0, Math.min(limit, docs.size()));
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private static Object getPath(Document doc, String[] parts, int index) {
        Object current = doc;
        for (int i = index; i < parts.length; i++) {
            if (current instanceof Document d) current = d.get(parts[i]);
            else if (current instanceof Map<?, ?> m) current = m.get(parts[i]);
            else return null;
            if (current == null) return null;
        }
        return current;
    }

    @SuppressWarnings("unchecked")
    private static void setPath(Document doc, String[] parts, int index, Object value) {
        String key = parts[index];
        if (index == parts.length - 1) {
            doc.put(key, value);
            return;
        }
        Object next = doc.get(key);
        Document child;
        if (next instanceof Document d) {
            child = d;
        } else if (next instanceof Map<?, ?> m) {
            child = new Document();
            for (Map.Entry<?, ?> e : m.entrySet()) child.put(String.valueOf(e.getKey()), e.getValue());
            doc.put(key, child);
        } else {
            child = new Document();
            doc.put(key, child);
        }
        setPath(child, parts, index + 1, value);
    }

    private static void unsetPath(Document doc, String[] parts, int index) {
        String key = parts[index];
        if (index == parts.length - 1) {
            doc.remove(key);
            return;
        }
        Object next = doc.get(key);
        if (next instanceof Document child) {
            unsetPath(child, parts, index + 1);
            if (child.isEmpty()) doc.remove(key);
        }
    }

    private static double numericValue(Object value) {
        return value instanceof Number n ? n.doubleValue() : 0.0;
    }
}
