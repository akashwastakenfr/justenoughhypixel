package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.menus.command.blockGui.EnchantingTableMenu;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.command.builder.Command;

public class EnchantTableCommand extends Command {
    public EnchantTableCommand() {
        super("et", "etable", "enchantingtable");

        setDefaultExecutor((sender, _) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            EnchantingTableMenu.open(player, 60);
        });
    }
}
