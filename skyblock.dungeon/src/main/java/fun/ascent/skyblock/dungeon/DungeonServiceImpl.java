package fun.ascent.skyblock.dungeon;

import fun.ascent.common.redis.RedisManager;
import fun.ascent.common.util.ProxyTransfer;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.profiles.ProfileManager;
import net.minestom.server.MinecraftServer;
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.timer.TaskSchedule;

import static fun.ascent.common.StringUtility.text;

public class DungeonServiceImpl implements DungeonService {

    @Override
    public void startDungeon(SkyblockPlayer player, String floorInput) {
        try {
            DungeonFloor floor = DungeonFloor.fromString(floorInput);
            if (floor == null) {
                player.sendMessage(text("<red>Unknown floor: <white>" + floorInput));
                return;
            }

            DungeonManager manager = DungeonManager.get();
            DungeonInstance current = manager.getDungeon(player.getUuid());
            if (current != null && !current.isCompleted() && !current.isDestroyed()) {
                if (current.floor() == floor) {
                    manager.addPlayer(player, current);
                    player.sendMessage(text("<yellow>You are already in <red>" + current.floor().displayName() + "<yellow>."));
                    return;
                }
                manager.removePlayer(player);
            }

            DungeonInstance dungeon = manager.findOrCreateDungeon(floor, player.getUuid());
            manager.addPlayer(player, dungeon);
            player.sendMessage(text("<green>Entering <red>" + floor.displayName() + "<green>..."));
        } catch (Exception e) {
            player.sendMessage(text("<red>Error creating dungeon: " + e.getMessage()));
            e.printStackTrace();
        }
    }

    @Override
    public void leaveDungeon(SkyblockPlayer player) {
        DungeonManager manager = DungeonManager.get();
        DungeonInstance current = manager.getDungeon(player.getUuid());
        if (current == null) {
            player.sendMessage(text("<red>You are not in a dungeon."));
            return;
        }
        manager.removePlayer(player);
        player.sendMessage(text("<gray>Leaving the dungeon..."));
        try {
            if (player.getActiveProfile() != null) {
                ProfileManager.saveProfile(player.getActiveProfile().profileID);
            }
        } catch (Exception ignored) {}
        String dest = DungeonFloors.findDungeonHubServer();
        if (dest != null) {
            ProxyTransfer.send(player, dest);
        } else {
            player.sendMessage(text("<red>Could not find the Dungeon Hub server; try reconnecting."));
        }
    }

    @Override
    public void handleDroomCommand(SkyblockPlayer player, String action, String name) {
        DroomCommandExecutor.execute(player, action, name);
    }

    @Override
    public void initialize() {
        DungeonManager.get().initialize();
    }

    @Override
    public void handlePlayerJoinPre(SkyblockPlayer player, AsyncPlayerConfigurationEvent event) {
        try {
            String pending = null;
            try {
                pending = RedisManager.get().getPendingDungeonFloor(player.getUuid().toString());
                RedisManager.get().clearPendingDungeonFloor(player.getUuid().toString());
            } catch (Exception ignored) {}

            String canonical = DungeonFloors.normalize(pending);
            if (canonical == null) canonical = "F1";
            DungeonFloor floor = DungeonFloor.fromString(canonical);
            if (floor == null) floor = DungeonFloor.FLOOR_1;

            DungeonManager manager = DungeonManager.get();
            DungeonInstance dungeon = manager.findOrCreateDungeon(floor, player.getUuid());
            manager.prepareJoin(player, dungeon);
            event.setSpawningInstance(dungeon.instance());
            player.setRespawnPoint(dungeon.spawnPosition());

            final DungeonInstance joined = dungeon;
            MinecraftServer.getSchedulerManager()
                    .buildTask(() -> {
                        if (player.isOnline() && player.getInstance() == joined.instance()) {
                            joined.sendWelcome(player);
                        }
                    })
                    .delay(TaskSchedule.tick(10))
                    .schedule();
        } catch (Exception e) {
            System.err.println("[Dungeon] Error handling player spawn on Dungeon server: " + e.getMessage());
            e.printStackTrace();
            // Absolutely never leave a player without an instance
            try {
                DungeonInstance dungeon = DungeonManager.get().createDungeon(DungeonFloor.ENTRANCE);
                DungeonManager.get().prepareJoin(player, dungeon);
                event.setSpawningInstance(dungeon.instance());
                player.setRespawnPoint(dungeon.spawnPosition());
            } catch (Exception fatal) {
                System.err.println("[Dungeon] Fallback dungeon failed: " + fatal.getMessage());
                fatal.printStackTrace();
            }
        }
    }

    @Override
    public String getDungeonName(java.util.UUID playerUuid, Instance playerInstance) {
        try {
            DungeonInstance dungeon = DungeonManager.get().getDungeon(playerUuid);
            if (dungeon != null && dungeon.instance() != null && dungeon.instance().equals(playerInstance)) {
                return "<gray> ⏣</gray> <red>The Catacombs <gray>(" + dungeon.floor().shortName() + ")";
            }
        } catch (Exception ignored) {}
        return null;
    }
}
