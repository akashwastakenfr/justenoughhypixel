package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.auction.AuctionHouse;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.command.builder.Command;

/** /ah (aliases /auction, /auctions): opens the Hypixel-style Auction House menu. */
public class AuctionCommand extends Command {

    public AuctionCommand() {
        super("ah", "auction", "auctions");

        setDefaultExecutor((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) {
                sender.sendMessage("This command can only be run by players.");
                return;
            }
            AuctionHouse.open(player);
        });
    }
}
