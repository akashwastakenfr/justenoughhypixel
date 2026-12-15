package fun.ascent.database;

import org.bson.Document;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Repository for Skyblock profile documents ("skyblock_profiles" collection).
 */
public final class SkyblockRepository {

    private static final String COLLECTION = "skyblock_profiles";

    private SkyblockRepository() {
    }

    public static Document getProfile(UUID profileID) {
        return Database.get(COLLECTION, profileID.toString());
    }

    public static void saveProfile(UUID profileID, Document doc) {
        Database.put(COLLECTION, profileID.toString(), doc);
    }

    public static List<Document> getProfilesForPlayer(UUID playerUUID) {
        String memberKey = playerUUID.toString();
        List<Document> out = new ArrayList<>();
        for (Document doc : Database.all(COLLECTION)) {
            Object members = doc.get("members");
            if (members instanceof Document m && m.containsKey(memberKey)) {
                out.add(doc);
            }
        }
        return out;
    }

    public static void deleteProfile(UUID profileID) {
        Database.delete(COLLECTION, profileID.toString());
    }
}
