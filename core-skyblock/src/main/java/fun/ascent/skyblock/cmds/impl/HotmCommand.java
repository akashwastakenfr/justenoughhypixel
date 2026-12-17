package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.hotm.HotmGameplayListener;
import fun.ascent.skyblock.hotm.HotmTree;
import fun.ascent.skyblock.hotm.MiningCommissions;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;

import static fun.ascent.common.StringUtility.text;

public class HotmCommand extends Command {

    public HotmCommand() {
        super("hotm", "heartofthemountain");
        HotmGameplayListener.register();

        setDefaultExecutor((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            HotmTree tree = HotmTree.of(player);
            if (tree == null) {
                player.sendMessage(text("<red>No active SkyBlock profile."));
                return;
            }
            tree.openMenu(0);
        });

        var commissionsArg = ArgumentType.Literal("commissions");
        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            MiningCommissions.openMenu(player);
        }, commissionsArg);
    }
}
