package fun.ascent.skyblock.cmds.impl;

import fun.ascent.common.redis.RedisManager;
import fun.ascent.common.util.ProxyTransfer;
import fun.ascent.skyblock.dungeon.DungeonFloors;
import fun.ascent.skyblock.dungeon.DungeonServiceRegistry;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.profiles.ProfileManager;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;

import static fun.ascent.common.StringUtility.text;

public class DungeonCommand extends Command {

    public DungeonCommand() {
        super("dungeon");

        var floorArg = ArgumentType.String("floor");

        setDefaultExecutor((sender, _) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            String serverType = System.getenv().getOrDefault("ASCENT_SERVER_TYPE", "HUB");
            if (serverType.equalsIgnoreCase("DUNGEON")) {
                player.sendMessage(text("<yellow>Usage: <white>/dungeon <e|f1-f7|m1-m7> <gray>or <white>/dungeon leave"));
                player.sendMessage(text("<gray>Floors: <yellow>E, F1-F7, M1-M7"));
                return;
            }
            fun.ascent.skyblock.dungeon.gui.DungeonFloorMenu.open(player);
        });

        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            String input = context.get(floorArg);
            if (input.equalsIgnoreCase("leave") || input.equalsIgnoreCase("l")) {
                executeLeave(player);
                return;
            }
            executeDungeon(player, input);
        }, floorArg);
    }

    private void executeDungeon(SkyblockPlayer player, String floorInput) {
        String serverType = System.getenv().getOrDefault("ASCENT_SERVER_TYPE", "HUB");
        String floor = DungeonFloors.normalize(floorInput);
        if (floor == null) {
            player.sendMessage(text("<red>Unknown floor: <white>" + floorInput));
            player.sendMessage(text("<gray>Floors: <yellow>E/F0, F1-F7, M1-M7 <gray>(<yellow>/dungeon <floor><gray>)"));
            return;
        }

        if (serverType.equalsIgnoreCase("DUNGEON")) {
            if (DungeonServiceRegistry.get() != null) {
                DungeonServiceRegistry.get().startDungeon(player, floor);
            } else {
                player.sendMessage(text("<red>Dungeon system is not initialized on this server."));
            }
            return;
        }

        String targetServer = DungeonFloors.findDungeonServer();
        if (targetServer == null) {
            player.sendMessage(text("<red>Dungeon server is currently offline!"));
            return;
        }
        if (player.getActiveProfile() != null) {
            ProfileManager.saveProfile(player.getActiveProfile().profileID);
        }
        try {
            RedisManager.get().setPendingDungeonFloor(player.getUuid().toString(), floor);
        } catch (Exception e) {
            player.sendMessage(text("<red>Dungeon queue is unavailable right now."));
            return;
        }
        player.sendMessage(text("<green>Entering <red>" + DungeonFloors.displayName(floor) + "<green>..."));
        ProxyTransfer.send(player, targetServer);
    }

    private void executeLeave(SkyblockPlayer player) {
        String serverType = System.getenv().getOrDefault("ASCENT_SERVER_TYPE", "HUB");
        if (!serverType.equalsIgnoreCase("DUNGEON") || DungeonServiceRegistry.get() == null) {
            player.sendMessage(text("<red>You are not in a dungeon."));
            return;
        }
        DungeonServiceRegistry.get().leaveDungeon(player);
    }
}
