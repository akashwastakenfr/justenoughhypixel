package fun.ascent.database;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bson.Document;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Read-only lookup for a player's party from the party-data collection.
 */
public final class PartyLookup {

    private static final String COLLECTION = "party-data";

    private PartyLookup() {
    }

    public record PartyMember(UUID uuid, String role, boolean joined) {
    }

    public record PartyInfo(UUID partyUuid, List<PartyMember> members) {
        public PartyMember getLeader() {
            return members.stream()
                    .filter(m -> "LEADER".equals(m.role()))
                    .findFirst()
                    .orElse(null);
        }
    }

    public static PartyInfo getPartyForPlayer(UUID playerUuid) {
        try {
            String target = playerUuid.toString();
            for (Document doc : Database.all(COLLECTION)) {
                String data = doc.getString("data");
                if (data == null) continue;

                JsonObject json = JsonParser.parseString(data).getAsJsonObject();
                JsonArray membersArray = json.getAsJsonArray("members");
                if (membersArray == null) continue;

                boolean found = false;
                for (JsonElement element : membersArray) {
                    JsonObject memberObj = element.getAsJsonObject();
                    if (memberObj.has("uuid") && target.equals(memberObj.get("uuid").getAsString())) {
                        found = true;
                        break;
                    }
                }
                if (!found) continue;

                UUID partyUuid = UUID.fromString(json.get("uuid").getAsString());
                List<PartyMember> members = new ArrayList<>();
                for (JsonElement element : membersArray) {
                    JsonObject memberObj = element.getAsJsonObject();
                    UUID uuid = UUID.fromString(memberObj.get("uuid").getAsString());
                    String role = memberObj.has("role") ? memberObj.get("role").getAsString() : "MEMBER";
                    boolean joined = !memberObj.has("joined") || memberObj.get("joined").getAsBoolean();
                    members.add(new PartyMember(uuid, role, joined));
                }
                return new PartyInfo(partyUuid, members);
            }
            return null;
        } catch (Exception e) {
            System.err.println("[PartyLookup] Failed to load party for " + playerUuid + ": " + e.getMessage());
            return null;
        }
    }
}
