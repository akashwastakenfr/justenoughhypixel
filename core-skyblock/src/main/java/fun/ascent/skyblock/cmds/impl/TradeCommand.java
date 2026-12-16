package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.trade.TradeManager;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;

import static fun.ascent.common.StringUtility.text;

public class TradeCommand extends Command {
    public TradeCommand() {
        super("trade");

        var playerArg = ArgumentType.Word("player");

        setDefaultExecutor((sender, _) -> {
            if (sender instanceof SkyblockPlayer player) {
                player.sendMessage(text("<red>Usage: /trade <player>"));
            }
        });

        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            String targetName = context.get(playerArg);
            SkyblockPlayer target = TradeManager.findOnline(targetName);
            if (target == null) {
                player.sendMessage(text("<red>Player <yellow>" + targetName + " <red>is not online on this server."));
                return;
            }
            TradeManager.requestTrade(player, target);
        }, playerArg);
    }
}
