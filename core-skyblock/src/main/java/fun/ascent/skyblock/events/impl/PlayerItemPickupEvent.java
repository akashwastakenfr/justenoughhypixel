package fun.ascent.skyblock.events.impl;

import fun.ascent.skyblock.entity.display.DroppedItemEntity;
import fun.ascent.skyblock.events.SEvent;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.event.player.PlayerMoveEvent;
import net.minestom.server.item.ItemStack;
import net.minestom.server.network.packet.server.play.CollectItemPacket;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class PlayerItemPickupEvent extends SEvent<PlayerMoveEvent> {

    @Override
    public void onEvent(PlayerMoveEvent event) {
        if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;

        DroppedItemEntity.getDroppedItems().computeIfPresent(player, (unused, list) -> {
            List<DroppedItemEntity> pickedUp = new ArrayList<>();
            Iterator<DroppedItemEntity> iterator = list.iterator();
            while (iterator.hasNext()) {
                DroppedItemEntity item = iterator.next();
                if (item.isRemoved()) {
                    iterator.remove();
                    continue;
                }
                if (item.canPickup() && item.getPosition().distance(player.getPosition()) <= 1.5) {
                    iterator.remove();
                    pickedUp.add(item);
                }
            }

            for (DroppedItemEntity item : pickedUp) {
                if (item.isRemoved()) continue;
                ItemStack droppedStack = item.getDroppedItemStack();
                player.sendPacket(new CollectItemPacket(
                        item.getEntityId(),
                        player.getEntityId(),
                        droppedStack.amount()
                ));
                player.getInventory().addItemStack(droppedStack);
                item.remove();
            }
            return list.isEmpty() ? null : list;
        });
    }
}
