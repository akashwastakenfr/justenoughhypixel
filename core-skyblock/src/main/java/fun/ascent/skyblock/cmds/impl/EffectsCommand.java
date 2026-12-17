package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.menus.EffectsMenu;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.command.builder.Command;

public class EffectsCommand extends Command {
    public EffectsCommand() {
        super("effects", "effect");
        setDefaultExecutor((sender, _) -> {
            if (sender instanceof SkyblockPlayer player) {
                EffectsMenu.open(player);
            }
        });
    }
}
