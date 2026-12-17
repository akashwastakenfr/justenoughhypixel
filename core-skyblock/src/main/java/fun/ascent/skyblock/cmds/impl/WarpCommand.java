package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.world.ServerTeleport;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;

import java.util.LinkedHashMap;
import java.util.Map;

import static fun.ascent.common.StringUtility.text;

public class WarpCommand extends Command {

    private static final Map<String, ServerTeleport.Destination> WARPS = new LinkedHashMap<>();

    static {
        WARPS.put("is", ServerTeleport.Destination.ISLAND);
        WARPS.put("dh", ServerTeleport.Destination.DUNGEON_HUB);
    }

    public WarpCommand() {
        super("warp");

        var warpArg = ArgumentType.Word("destination").from(WARPS.keySet().toArray(String[]::new));

        setDefaultExecutor((sender, _) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            player.sendMessage(text("<yellow>Available warps: <white>" + String.join(", ", WARPS.keySet())));
        });

        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;

            String warpName = context.get(warpArg);
            ServerTeleport.Destination dest = WARPS.get(warpName.toLowerCase());
            if (dest == null) {
                player.sendMessage(text("<red>Unknown warp! Available: <white>" + String.join(", ", WARPS.keySet())));
                return;
            }
            ServerTeleport.warp(player, dest);
        }, warpArg);
    }
}
