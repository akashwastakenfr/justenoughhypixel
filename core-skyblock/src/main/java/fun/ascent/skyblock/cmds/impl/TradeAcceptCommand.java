package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.trade.TradeManager;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;

import static fun.ascent.common.StringUtility.text;

public class TradeAcceptCommand extends Command {
    public TradeAcceptCommand() {
        super("tradeaccept", "ta");

        var playerArg = ArgumentType.Word("player");

        setDefaultExecutor((sender, _) -> {
            if (sender instanceof SkyblockPlayer player) {
                player.sendMessage(text("<red>Usage: /tradeaccept <player>"));
            }
        });

        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            TradeManager.acceptTrade(player, context.get(playerArg));
        }, playerArg);
    }
}
