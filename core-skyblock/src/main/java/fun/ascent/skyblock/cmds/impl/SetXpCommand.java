package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;

import static fun.ascent.common.StringUtility.text;

/** Sets the vanilla Minecraft XP level used by enchanting tables and /enchant. */
public class SetXpCommand extends Command {
    public SetXpCommand() {
        super("setxp");

        var levelArg = ArgumentType.Integer("levels");
        var addLiteral = ArgumentType.Literal("add");
        var addArg = ArgumentType.Integer("levels");

        setDefaultExecutor((sender, _) -> {
            if (sender instanceof SkyblockPlayer player) {
                player.sendMessage(text("<yellow>Usage: <white>/setxp <levels> <gray>or <white>/setxp add <levels>"));
            }
        });

        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            int levels = Math.max(0, Math.min(100_000, context.get(levelArg)));
            player.setLevel(levels);
            player.setExp(0f);
            player.sendMessage(text("<green>Set your XP level to <yellow>" + levels + "<green>."));
        }, levelArg);

        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            int add = Math.max(0, Math.min(100_000, context.get(addArg)));
            int levels = Math.min(100_000, Math.max(0, player.getLevel()) + add);
            player.setLevel(levels);
            player.setExp(0f);
            player.sendMessage(text("<green>Added <yellow>" + add + " <green>XP levels. You now have <yellow>" + levels + " <green>levels."));
        }, addLiteral, addArg);
    }
}
