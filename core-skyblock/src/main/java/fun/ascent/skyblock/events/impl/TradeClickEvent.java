package fun.ascent.skyblock.events.impl;

import fun.ascent.skyblock.events.SEvent;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.trade.TradeManager;
import net.minestom.server.event.inventory.InventoryPreClickEvent;

public class TradeClickEvent extends SEvent<InventoryPreClickEvent> {
    @Override
    public void onEvent(InventoryPreClickEvent event) {
        if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
        if (TradeManager.getSession(player.getUuid()) == null) return;
        event.setCancelled(true);
        TradeManager.handleClick(player, event.getInventory(), event.getSlot(), event.getClick());
    }
}
