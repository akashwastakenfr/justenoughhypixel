package fun.ascent.skyblock.events.impl;

import fun.ascent.skyblock.events.SEvent;
import fun.ascent.skyblock.gui.PlayerProfileMenu;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.entity.PlayerHand;
import net.minestom.server.event.player.PlayerEntityInteractEvent;

public class PlayerInteractPlayerEvent extends SEvent<PlayerEntityInteractEvent> {
    @Override
    public void onEvent(PlayerEntityInteractEvent event) {
        if (event.getHand() != PlayerHand.MAIN) return;
        if (!(event.getPlayer() instanceof SkyblockPlayer viewer)) return;
        if (!(event.getTarget() instanceof SkyblockPlayer target)) return;
        if (viewer == target) return;
        if (viewer.getActiveProfile() == null) return;
        PlayerProfileMenu.open(viewer, target);
    }
}
