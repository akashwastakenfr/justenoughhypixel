package fun.ascent.service.party;

import fun.ascent.common.party.FullParty;
import fun.ascent.common.party.PendingParty;
import fun.ascent.common.service.MongoDB;
import fun.ascent.database.Database;
import org.bson.Document;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record PartyDatabase(String playerId) implements MongoDB {
    private static final String PARTY_COLLECTION = "party-data";
    private static final String INVITES_COLLECTION = "party-pending-invites";

    @Override
    public void connect(String ignored) {
        Database.connect(Database.defaultPath());
    }

    public FullParty getParty(UUID partyUuid) {
        Document doc = Database.get(PARTY_COLLECTION, partyUuid.toString());
        if (doc == null) return null;
        String data = doc.getString("data");
        return data != null ? FullParty.getStaticSerializer().deserialize(data) : null;
    }

    public FullParty getPartyByMember(UUID memberUuid) {
        String member = memberUuid.toString();
        for (Document doc : Database.find(PARTY_COLLECTION, d -> {
            Object members = d.get("members");
            return members instanceof List<?> list && list.contains(member);
        })) {
            String data = doc.getString("data");
            if (data != null) return FullParty.getStaticSerializer().deserialize(data);
        }
        return null;
    }

    public void saveParty(FullParty party) {
        String serialized = party.getSerializer().serialize(party);
        List<String> memberUuids = new ArrayList<>();
        for (FullParty.Member m : party.getMembers()) {
            memberUuids.add(m.getUuid().toString());
        }
        Database.upsert(PARTY_COLLECTION, party.getUuid().toString(), doc -> {
            doc.put("data", serialized);
            doc.put("members", memberUuids);
        });
    }

    public void deleteParty(UUID partyUuid) {
        Database.delete(PARTY_COLLECTION, partyUuid.toString());
    }

    public List<PendingParty> getPendingInvitesFor(UUID playerUuid) {
        return mapInvites(Database.find(INVITES_COLLECTION,
                doc -> playerUuid.toString().equals(doc.getString("invitee"))));
    }

    public List<PendingParty> getPendingInvitesFrom(UUID leaderUuid) {
        return mapInvites(Database.find(INVITES_COLLECTION,
                doc -> leaderUuid.toString().equals(doc.getString("leader"))));
    }

    public List<PendingParty> getAllPendingInvites() {
        return mapInvites(Database.all(INVITES_COLLECTION));
    }

    private static List<PendingParty> mapInvites(List<Document> docs) {
        List<PendingParty> invites = new ArrayList<>();
        for (Document doc : docs) {
            String data = doc.getString("data");
            if (data != null) {
                invites.add(PendingParty.getStaticSerializer().deserialize(data));
            }
        }
        return invites;
    }

    public void addPendingInvite(PendingParty invite) {
        String id = invite.resultPartyUUID().toString();
        Document doc = new Document("_id", id)
                .append("invitee", invite.invitee().toString())
                .append("leader", invite.leader().toString())
                .append("data", invite.getSerializer().serialize(invite))
                .append("timestamp", System.currentTimeMillis());
        Database.put(INVITES_COLLECTION, id, doc);
    }

    public void removePendingInvite(UUID inviteUUID) {
        Database.delete(INVITES_COLLECTION, inviteUUID.toString());
    }

    public void removePendingInvitesFor(UUID playerUuid) {
        Database.deleteWhere(INVITES_COLLECTION,
                doc -> playerUuid.toString().equals(doc.getString("invitee")));
    }

    public PendingParty getPendingInvite(UUID inviteUUID) {
        Document doc = Database.get(INVITES_COLLECTION, inviteUUID.toString());
        if (doc == null) return null;
        return PendingParty.getStaticSerializer().deserialize(doc.getString("data"));
    }

    public static Document getPendingInviteDoc(UUID inviteUUID) {
        return Database.get(INVITES_COLLECTION, inviteUUID.toString());
    }

    public boolean hasPendingInvite(UUID invitee, UUID leader) {
        return !Database.find(INVITES_COLLECTION, doc ->
                invitee.toString().equals(doc.getString("invitee"))
                        && leader.toString().equals(doc.getString("leader"))).isEmpty();
    }

    @Override
    public void set(String key, Object value) {
        insertOrUpdate(key, value);
    }

    @Override
    public Object get(String key, Object def) {
        Document doc = Database.get(PARTY_COLLECTION, playerId);
        if (doc == null) return def;
        Object value = doc.get(key);
        return value != null ? value : def;
    }

    @Override
    public void insertOrUpdate(String key, Object value) {
        if (playerId == null) return;
        Database.upsert(PARTY_COLLECTION, playerId, doc -> doc.put(key, value));
    }

    @Override
    public boolean remove(String id) {
        return Database.delete(PARTY_COLLECTION, id);
    }

    public boolean exists() {
        return playerId != null && Database.exists(PARTY_COLLECTION, playerId);
    }
}
