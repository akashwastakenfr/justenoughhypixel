package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.world.ServerTeleport;
import net.minestom.server.command.builder.Command;

public class IslandCommand extends Command {

    public IslandCommand() {
        super("island", "is");
        setDefaultExecutor((sender, _) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            ServerTeleport.warp(player, ServerTeleport.Destination.ISLAND);
        });
    }
}
