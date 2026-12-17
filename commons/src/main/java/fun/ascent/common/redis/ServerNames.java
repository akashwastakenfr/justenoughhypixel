package fun.ascent.common.redis;

import java.util.List;

/**
 * Canonical server role naming scheme used by Redis pings.
 *
 * lobby-<n>    main lobby
 * hub-<n>      SkyBlock hub
 * sbi-<n>      SkyBlock island
 * dh-<n>       Dungeon hub
 * dg-<n>       Catacombs dungeon instance server
 *
 * Legacy names (skyblock, island, dungeon-hub, dungeon-*) are still accepted
 * as fallbacks so older deployments keep working during a rolling update.
 */
public final class ServerNames {

    private ServerNames() {}

    private static String first(String primaryPrefix, String... fallbacks) {
        String name = ServerLookup.findAnyByPrefix(primaryPrefix);
        if (name != null) return name;
        for (String fallback : fallbacks) {
            name = ServerLookup.findAnyByPrefix(fallback);
            if (name != null) return name;
        }
        return null;
    }

    public static String lobby() {
        return first("lobby-", "lobby");
    }

    public static String hub() {
        return first("hub-", "skyblock");
    }

    public static String island() {
        return first("sbi-", "island");
    }

    public static String dungeonHub() {
        return first("dh-", "dungeon-hub");
    }

    public static String dungeon() {
        String name = ServerLookup.findAnyByPrefix("dg-");
        if (name != null) return name;
        List<ServerPing> legacy = ServerLookup.findByPrefix("dungeon-");
        for (ServerPing ping : legacy) {
            String n = ping.serverName();
            if (n != null && !n.startsWith("dungeon-hub") && !n.startsWith("dh-")) return n;
        }
        return null;
    }
}
