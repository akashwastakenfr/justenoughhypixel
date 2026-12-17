package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.menus.PetsMenu;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.command.builder.Command;

/** Opens the Pets menu: /pets (aliases match Hypixel's /petmenu, /petsmenu, /viewpetsmenu). */
public class PetsCommand extends Command {
    public PetsCommand() {
        super("pets", "petmenu", "petsmenu", "viewpetsmenu");
        setDefaultExecutor((sender, _) -> {
            if (sender instanceof SkyblockPlayer player) {
                PetsMenu.open(player);
            }
        });
    }
}
