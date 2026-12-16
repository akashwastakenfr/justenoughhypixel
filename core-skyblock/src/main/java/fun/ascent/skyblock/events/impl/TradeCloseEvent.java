package fun.ascent.skyblock.events.impl;

import fun.ascent.skyblock.events.SEvent;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.trade.TradeManager;
import net.minestom.server.event.inventory.InventoryCloseEvent;

public class TradeCloseEvent extends SEvent<InventoryCloseEvent> {
    @Override
    public void onEvent(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
        TradeManager.handleClose(player, event.getInventory());
    }
}
