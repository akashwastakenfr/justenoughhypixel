package fun.ascent.database;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bson.Document;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Read-only lookup for a player's friend list from the friend-data collection.
 */
public final class FriendLookup {

    private static final String COLLECTION = "friend-data";

    private FriendLookup() {
    }

    public record FriendEntry(UUID uuid, String nickname, boolean bestFriend, long addedTimestamp) {
    }

    public static List<UUID> getFriendUuids(UUID playerUuid) {
        List<FriendEntry> entries = getFriendEntries(playerUuid);
        if (entries.isEmpty()) return Collections.emptyList();
        List<UUID> out = new ArrayList<>(entries.size());
        for (FriendEntry entry : entries) out.add(entry.uuid());
        return out;
    }

    public static List<FriendEntry> getFriendEntries(UUID playerUuid) {
        try {
            Document doc = Database.get(COLLECTION, playerUuid.toString());
            if (doc == null) return Collections.emptyList();
            String data = doc.getString("data");
            if (data == null) return Collections.emptyList();

            JsonObject json = JsonParser.parseString(data).getAsJsonObject();
            JsonArray friendsArray = json.getAsJsonArray("friends");
            if (friendsArray == null) return Collections.emptyList();

            List<FriendEntry> entries = new ArrayList<>(friendsArray.size());
            for (JsonElement element : friendsArray) {
                JsonObject obj = element.getAsJsonObject();
                if (!obj.has("uuid")) continue;
                UUID uuid = UUID.fromString(obj.get("uuid").getAsString());
                String nickname = obj.has("nickname") && !obj.get("nickname").isJsonNull()
                        ? obj.get("nickname").getAsString() : null;
                boolean bestFriend = obj.has("bestFriend") && obj.get("bestFriend").getAsBoolean();
                long addedTimestamp = obj.has("addedTimestamp") ? obj.get("addedTimestamp").getAsLong() : 0;
                entries.add(new FriendEntry(uuid, nickname, bestFriend, addedTimestamp));
            }
            return entries;
        } catch (Exception e) {
            System.err.println("[FriendLookup] Failed to load friends for " + playerUuid + ": " + e.getMessage());
            return Collections.emptyList();
        }
    }
}
