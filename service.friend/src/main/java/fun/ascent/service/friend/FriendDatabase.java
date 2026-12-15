package fun.ascent.service.friend;

import fun.ascent.common.friends.FriendData;
import fun.ascent.common.friends.PendingFriendRequest;
import fun.ascent.common.service.MongoDB;
import fun.ascent.database.Database;
import org.bson.Document;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record FriendDatabase(String playerId) implements MongoDB {
    private static final String FRIEND_COLLECTION = "friend-data";
    private static final String REQUESTS_COLLECTION = "pending-friend-requests";

    @Override
    public void connect(String ignored) {
        Database.connect(Database.defaultPath());
    }

    public FriendData getFriendData(UUID playerUuid) {
        Document doc = Database.get(FRIEND_COLLECTION, playerUuid.toString());
        if (doc == null) return null;
        String data = doc.getString("data");
        return data != null ? FriendData.getStaticSerializer().deserialize(data) : null;
    }

    public void saveFriendData(FriendData data) {
        String serialized = data.getSerializer().serialize(data);
        String id = data.getPlayerUuid().toString();
        Database.upsert(FRIEND_COLLECTION, id, doc -> doc.put("data", serialized));
    }

    public List<PendingFriendRequest> getPendingRequestsFor(UUID playerUuid) {
        return mapRequests(Database.find(REQUESTS_COLLECTION,
                doc -> playerUuid.toString().equals(doc.getString("to"))));
    }

    public List<PendingFriendRequest> getPendingRequestsFrom(UUID playerUuid) {
        return mapRequests(Database.find(REQUESTS_COLLECTION,
                doc -> playerUuid.toString().equals(doc.getString("from"))));
    }

    public List<PendingFriendRequest> getAllPendingRequests() {
        return mapRequests(Database.all(REQUESTS_COLLECTION));
    }

    private static List<PendingFriendRequest> mapRequests(List<Document> docs) {
        List<PendingFriendRequest> requests = new ArrayList<>();
        for (Document doc : docs) {
            String data = doc.getString("data");
            if (data != null) {
                requests.add(PendingFriendRequest.getStaticSerializer().deserialize(data));
            }
        }
        return requests;
    }

    public void addPendingRequest(PendingFriendRequest request) {
        String id = request.getFrom().toString() + "_" + request.getTo().toString();
        Document doc = new Document("_id", id)
                .append("from", request.getFrom().toString())
                .append("to", request.getTo().toString())
                .append("data", request.getSerializer().serialize(request));
        Database.put(REQUESTS_COLLECTION, id, doc);
    }

    public void removePendingRequest(UUID from, UUID to) {
        String id = from.toString() + "_" + to.toString();
        Database.delete(REQUESTS_COLLECTION, id);
    }

    public boolean hasPendingRequest(UUID from, UUID to) {
        return Database.exists(REQUESTS_COLLECTION, from.toString() + "_" + to.toString());
    }

    public PendingFriendRequest getPendingRequest(UUID from, UUID to) {
        String id = from.toString() + "_" + to.toString();
        Document doc = Database.get(REQUESTS_COLLECTION, id);
        if (doc == null) return null;
        return PendingFriendRequest.getStaticSerializer().deserialize(doc.getString("data"));
    }

    @Override
    public void set(String key, Object value) {
        insertOrUpdate(key, value);
    }

    @Override
    public Object get(String key, Object def) {
        Document doc = Database.get(FRIEND_COLLECTION, playerId);
        if (doc == null) return def;
        Object value = doc.get(key);
        return value != null ? value : def;
    }

    @Override
    public void insertOrUpdate(String key, Object value) {
        if (playerId == null) return;
        Database.upsert(FRIEND_COLLECTION, playerId, doc -> doc.put(key, value));
    }

    @Override
    public boolean remove(String id) {
        return Database.delete(FRIEND_COLLECTION, id);
    }

    public boolean exists() {
        return playerId != null && Database.exists(FRIEND_COLLECTION, playerId);
    }
}
