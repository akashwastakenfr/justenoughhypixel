package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.hotm.HotmGameplayListener;
import fun.ascent.skyblock.hotm.MiningCommissions;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.command.builder.Command;

/**
 * Standalone alias for the Mining Commissions board. Registration in
 * CommandCatalog is handled by the orchestrator:
 * commands.add(new CommissionsCommand());
 */
public class CommissionsCommand extends Command {

    public CommissionsCommand() {
        super("commissions", "commission", "miningcommissions");
        HotmGameplayListener.register();

        setDefaultExecutor((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            MiningCommissions.openMenu(player);
        });
    }
}
