package fun.ascent.skyblock.dungeon;

import fun.ascent.common.redis.ServerLookup;
import fun.ascent.common.redis.ServerPing;

import java.util.List;

/**
 * Shared helpers for Catacombs floor identifiers across the proxy, hub and
 * dungeon servers. Canonical ids: E, F1..F7, M1..M7.
 */
public final class DungeonFloors {

    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};

    public static final List<String> ALL = List.of(
            "E", "F1", "F2", "F3", "F4", "F5", "F6", "F7",
            "M1", "M2", "M3", "M4", "M5", "M6", "M7"
    );

    private DungeonFloors() {}

    public static String normalize(String input) {
        if (input == null) return null;
        String s = input.trim().toUpperCase();
        if (s.isEmpty()) return null;

        if (s.equals("E") || s.equals("ENTRANCE") || s.equals("FLOOR_0") || s.equals("0")) {
            return "E";
        }

        String compact = s.replace(" ", "").replace("_", "").replace("-", "");
        if (compact.equals("E") || compact.equals("ENTRANCE") || compact.equals("0")) return "E";

        for (int i = 1; i <= 7; i++) {
            if (compact.equals(String.valueOf(i))
                    || compact.equals("F" + i)
                    || compact.equals("FLOOR" + i)) {
                return "F" + i;
            }
        }

        for (int i = 1; i <= 7; i++) {
            if (compact.equals("M" + i)
                    || compact.equals("MASTER" + i)
                    || compact.equals("MASTERMODE" + i)
                    || compact.equals("MASTERFLOOR" + i)) {
                return "M" + i;
            }
        }

        return null;
    }

    public static int floorNumber(String canonical) {
        if (canonical == null || canonical.equals("E")) return 0;
        try {
            return Integer.parseInt(canonical.substring(1));
        } catch (Exception e) {
            return 0;
        }
    }

    public static boolean isMaster(String canonical) {
        return canonical != null && canonical.startsWith("M");
    }

    public static String displayName(String canonical) {
        if (canonical == null) return "The Catacombs";
        if (canonical.equals("E")) return "The Catacombs - Entrance";
        int n = floorNumber(canonical);
        String roman = (n >= 1 && n <= 7) ? ROMAN[n - 1] : String.valueOf(n);
        if (isMaster(canonical)) {
            return "Master Mode Catacombs - Floor " + roman;
        }
        return "The Catacombs - Floor " + roman;
    }

    public static String bossName(String canonical) {
        if (canonical == null) return "The Watcher";
        switch (canonical) {
            case "E": return "The Watcher";
            case "F1": case "M1": return "Bonzo";
            case "F2": case "M2": return "Scarf";
            case "F3": case "M3": return "The Professor";
            case "F4": case "M4": return "Thorn";
            case "F5": case "M5": return "Livid";
            case "F6": case "M6": return "Sadan";
            case "F7": case "M7": return "Necron";
            default: return "Dungeon Boss";
        }
    }

    public static String findDungeonServer() {
        List<ServerPing> servers = ServerLookup.findByPrefix("dungeon-");
        for (ServerPing ping : servers) {
            if (ping.serverName() != null && ping.serverName().startsWith("dungeon-")
                    && !ping.serverName().startsWith("dungeon-hub")) {
                return ping.serverName();
            }
        }
        // fall back to any "dungeonN" style server
        for (ServerPing ping : servers) {
            if (ping.serverName() != null && !ping.serverName().startsWith("dungeon-hub")
                    && !ping.serverName().equals("dungeon-hub")) {
                return ping.serverName();
            }
        }
        return null;
    }

    public static String findDungeonHubServer() {
        String hub = ServerLookup.findAnyByPrefix("dungeon-hub");
        if (hub != null) return hub;
        String skyblock = ServerLookup.findAnyByPrefix("skyblock");
        if (skyblock != null) return skyblock;
        return ServerLookup.findAnyByPrefix("lobby");
    }
}
