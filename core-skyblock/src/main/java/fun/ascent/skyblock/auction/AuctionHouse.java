package fun.ascent.skyblock.auction;

import fun.ascent.skyblock.player.SkyblockPlayer;

/** Public entry point for opening the Auction House from commands/NPCs. */
public final class AuctionHouse {

    private AuctionHouse() {
    }

    public static void open(SkyblockPlayer player) {
        if (player == null) return;
        AuctionMainMenu.open(player);
    }
}
