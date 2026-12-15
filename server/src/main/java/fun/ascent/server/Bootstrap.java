package fun.ascent.server;

import java.lang.reflect.Method;

/**
 * Single entry point for every Minestom role.
 *
 * <pre>
 *   java -cp JustEnoughHypixelServer.jar fun.ascent.server.Bootstrap hub
 *   java -cp JustEnoughHypixelServer.jar fun.ascent.server.Bootstrap island
 * </pre>
 *
 * Each role still runs in its own JVM with its own -Xmx so a heavy island
 * server can't starve the hub or dungeon processes. They simply share one
 * copy of the dependencies on disk.
 */
public final class Bootstrap {

    private Bootstrap() {
    }

    public static void main(String[] args) throws Exception {
        String role = (args.length > 0 ? args[0] : System.getenv().getOrDefault("ASCENT_ROLE", "hub"))
                .trim().toLowerCase();
        String mainClass = switch (role) {
            case "hub", "skyblock" -> "fun.ascent.skyblock.hub.HubServer";
            case "island" -> "fun.ascent.skyblock.island.IslandServer";
            case "dungeon" -> "fun.ascent.skyblock.dungeon.server.DungeonServer";
            case "dungeon-hub", "dungeon_hub" -> "fun.ascent.skyblock.dungeon_hub.DungeonHubServer";
            case "lobby" -> "fun.ascent.lobby.Main";
            default -> throw new IllegalArgumentException("Unknown role '" + role
                    + "' (expected hub, island, dungeon, dungeon-hub, or lobby)");
        };

        Method main = Class.forName(mainClass).getMethod("main", String[].class);
        main.invoke(null, (Object) new String[0]);
    }
}
