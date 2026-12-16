package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.menus.command.blockGui.AnvilMenu;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.command.builder.Command;

public class AnvilCommand extends Command {
    public AnvilCommand() {
        super("anvil", "forge");

        setDefaultExecutor((sender, _) -> {
            if (sender instanceof SkyblockPlayer player) {
                AnvilMenu.open(player);
            }
        });
    }
}
