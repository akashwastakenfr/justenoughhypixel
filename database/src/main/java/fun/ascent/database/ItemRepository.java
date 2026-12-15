package fun.ascent.database;

import org.bson.Document;

import java.util.ArrayList;
import java.util.List;

/**
 * Persisted Hypixel item cache ("hypixel_items_v3" collection).
 */
public final class ItemRepository {

    private static final String COLLECTION = "hypixel_items_v3";

    private ItemRepository() {
    }

    public static List<Document> getAllItems() {
        return new ArrayList<>(Database.all(COLLECTION));
    }

    public static void saveItem(String id, Document doc) {
        Database.put(COLLECTION, id, doc);
    }

    public static void saveItems(List<Document> docs) {
        for (Document doc : docs) {
            String id = doc.getString("_id");
            if (id == null) id = doc.getString("id");
            if (id != null) saveItem(id, doc);
        }
    }

    public static long getItemCount() {
        return Database.count(COLLECTION);
    }
}
