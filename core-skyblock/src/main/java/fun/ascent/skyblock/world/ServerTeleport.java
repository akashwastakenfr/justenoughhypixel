package fun.ascent.skyblock.world;

import fun.ascent.common.redis.RedisManager;
import fun.ascent.common.redis.ServerNames;
import fun.ascent.common.util.ProxyTransfer;
import fun.ascent.skyblock.dungeon.DungeonHubServiceRegistry;
import fun.ascent.skyblock.island.Island;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.profiles.ProfileManager;
import fun.ascent.skyblock.player.profiles.SkyblockProfile;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.GameMode;
import net.minestom.server.instance.Instance;

import static fun.ascent.common.StringUtility.text;

/**
 * Shared teleport/warp logic for /hub, /is, /warp and the Fast Travel menu.
 *
 * On the target's own server type this teleports the player to that server's
 * spawn instead of failing with "already here". From any other server it
 * performs a proxy transfer.
 */
public final class ServerTeleport {

    public enum Destination {
        HUB("SkyBlock Hub", "hub", "HUB"),
        ISLAND("Your Island", "island", "ISLAND"),
        DUNGEON_HUB("Dungeon Hub", "dungeon_hub", "DUNGEON_HUB");

        private final String displayName;
        private final String transferTarget;
        private final String serverType;

        Destination(String displayName, String transferTarget, String serverType) {
            this.displayName = displayName;
            this.transferTarget = transferTarget;
            this.serverType = serverType;
        }

        public String displayName() { return displayName; }
        public String transferTarget() { return transferTarget; }
        public String serverType() { return serverType; }

        public String findServer() {
            return switch (this) {
                case HUB -> ServerNames.hub();
                case ISLAND -> ServerNames.island();
                case DUNGEON_HUB -> ServerNames.dungeonHub();
            };
        }
    }

    private ServerTeleport() {}

    public static String currentServerType() {
        return System.getenv().getOrDefault("ASCENT_SERVER_TYPE", "HUB");
    }

    public static boolean isCurrentServer(Destination destination) {
        return currentServerType().equalsIgnoreCase(destination.serverType());
    }

    /**
     * Warps to the destination. If already on the correct server this just
     * teleports to that server's spawn point.
     */
    public static void warp(SkyblockPlayer player, Destination destination) {
        if (isCurrentServer(destination)) {
            switch (destination) {
                case HUB -> teleportHubSpawn(player);
                case ISLAND -> teleportIslandSpawn(player);
                case DUNGEON_HUB -> teleportDungeonHubSpawn(player);
            }
            return;
        }
        transfer(player, destination);
    }

    public static void teleportHubSpawn(SkyblockPlayer player) {
        Instance hub = WorldHandler.getLobby();
        Pos spawn = WorldHandler.getLobbySpawn();
        if (hub != null && player.getInstance() == hub) {
            player.teleport(spawn);
        } else if (hub != null) {
            player.setInstance(hub, spawn);
        } else {
            // Should not happen on the Hub server; fall back to the player's current world.
            player.teleport(spawn);
        }
        player.setGameMode(GameMode.SURVIVAL);
        player.sendMessage(text("<green>Teleporting to SkyBlock Hub..."));
        player.playSound(Sound.sound(Key.key("entity.enderman.teleport"), Sound.Source.PLAYER, 0.7f, 1.4f));
    }

    public static void teleportDungeonHubSpawn(SkyblockPlayer player) {
        Pos spawn = DungeonHubServiceRegistry.getSpawnPos();
        if (spawn == null) spawn = new Pos(0.5, 125, 0.5, 180, 0);
        Instance dh = DungeonHubServiceRegistry.getInstance();
        if (dh != null && player.getInstance() != dh) {
            player.setInstance(dh, spawn);
        } else {
            player.teleport(spawn);
        }
        player.setGameMode(GameMode.SURVIVAL);
        player.sendMessage(text("<green>Teleporting to Dungeon Hub..."));
        player.playSound(Sound.sound(Key.key("entity.enderman.teleport"), Sound.Source.PLAYER, 0.7f, 1.4f));
    }

    public static void teleportIslandSpawn(SkyblockPlayer player) {
        SkyblockProfile profile = player.getActiveProfile();
        if (profile == null) {
            player.sendMessage(text("<red>You don't have an active profile!"));
            return;
        }
        Island island = profile.island;
        if (island == null) {
            player.sendMessage(text("<red>Island system error!"));
            return;
        }
        Pos rawSpawn = profile.getSpawnPos();
        Pos spawn = rawSpawn != null ? rawSpawn : new Pos(7, 100, 5);
        if (island.isLoaded() && island.getInstance() != null) {
            if (player.getInstance() == island.getInstance()) {
                player.teleport(spawn);
            } else {
                player.setInstance(island.getInstance(), spawn);
            }
            player.setGameMode(GameMode.SURVIVAL);
            player.sendMessage(text("<green>Teleporting to your island!"));
            player.playSound(Sound.sound(Key.key("entity.enderman.teleport"), Sound.Source.PLAYER, 0.7f, 1.4f));
        } else {
            player.sendMessage(text("<yellow>Your island is loading, please wait..."));
            island.load().thenAccept(instance -> {
                if (instance == null) {
                    player.sendMessage(text("<red>Failed to load island!"));
                    return;
                }
                if (player.getInstance() == instance) {
                    player.teleport(spawn);
                } else {
                    player.setInstance(instance, spawn);
                }
                player.setGameMode(GameMode.SURVIVAL);
                player.sendMessage(text("<green>Island loaded! Teleporting..."));
            });
        }
    }

    public static void transfer(SkyblockPlayer player, Destination destination) {
        String targetServer = destination.findServer();
        if (targetServer == null) {
            player.sendMessage(text("<red>" + destination.displayName() + " is currently offline!"));
            return;
        }
        SkyblockProfile profile = player.getActiveProfile();
        if (profile != null) {
            try {
                ProfileManager.saveProfile(profile.profileID);
            } catch (Exception ignored) {}
        }
        if (RedisManager.isInitialized()) {
            RedisManager.get().setTransferTarget(player.getUuid().toString(), destination.transferTarget());
        }
        player.sendMessage(text("<green>Warping to " + destination.displayName() + "..."));
        player.playSound(Sound.sound(Key.key("entity.enderman.teleport"), Sound.Source.PLAYER, 0.7f, 1.4f));
        ProxyTransfer.send(player, targetServer);
    }
}
