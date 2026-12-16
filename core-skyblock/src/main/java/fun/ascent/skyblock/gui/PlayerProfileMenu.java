package fun.ascent.skyblock.gui;

import fun.ascent.common.gui.InventoryGUI;
import fun.ascent.common.item.GUIClickableItem;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.common.user.Rank;
import fun.ascent.common.user.User;
import fun.ascent.common.user.UserManager;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.stats.Stats;
import fun.ascent.skyblock.trade.TradeManager;
import net.kyori.adventure.text.Component;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;

import static fun.ascent.common.StringUtility.text;

public class PlayerProfileMenu extends InventoryGUI {

    private final SkyblockPlayer target;

    private PlayerProfileMenu(SkyblockPlayer target) {
        super("Player: " + target.getUsername(), InventoryType.CHEST_3_ROW);
        this.target = target;
    }

    public static void open(SkyblockPlayer viewer, SkyblockPlayer target) {
        new PlayerProfileMenu(target).open((Player) viewer);
    }

    @Override
    public void setItems(InventoryGUIOpenEvent e) {
        fill(FILLER_ITEM);
        set(GUIClickableItem.getCloseItem(22));

        set(new GUIClickableItem(11) {
            @Override
            public void run(InventoryPreClickEvent e, Player player) {
            }

            @Override
            public ItemStack.Builder getItem(Player player) {
                User user = UserManager.getUser(target.getUuid());
                Rank rank = user != null ? user.getRank() : Rank.DEFAULT;
                List<Component> lore = new ArrayList<>();
                lore.add(text("<gray>Username: <white>" + target.getUsername()));
                lore.add(text("<gray>Rank: " + rank.name()));
                lore.add(text("<gray>Health: <red>" + Math.round(target.maxStat(Stats.HEALTH))));
                lore.add(text("<gray>Defense: <green>" + Math.round(target.maxStat(Stats.DEFENSE))));
                lore.add(text("<gray>Strength: <red>" + Math.round(target.maxStat(Stats.STRENGTH))));
                lore.add(text("<gray>Crit Chance: <blue>" + Math.round(target.maxStat(Stats.CRITICAL_CHANCE)) + "%"));
                lore.add(text("<gray>Crit Damage: <blue>" + Math.round(target.maxStat(Stats.CRITICAL_DAMAGE)) + "%"));
                lore.add(text("<gray>Speed: <white>" + Math.round(target.maxStat(Stats.SPEED))));
                lore.add(text("<gray>Intelligence: <aqua>" + Math.round(target.maxStat(Stats.INTELLIGENCE))));
                if (target.getSkin() != null) {
                    return ItemStackCreator.getStackHead(
                            text("<gold>" + target.getUsername()),
                            target.getSkin(),
                            1,
                            lore
                    );
                }
                return ItemStackCreator.getStack(
                        "<gold>" + target.getUsername(),
                        Material.PLAYER_HEAD,
                        1,
                        lore.toArray(new Component[0])
                );
            }
        });

        set(new GUIClickableItem(15) {
            @Override
            public void run(InventoryPreClickEvent e, Player player) {
                if (player instanceof SkyblockPlayer viewer) {
                    player.closeInventory();
                    TradeManager.requestTrade(viewer, target);
                }
            }

            @Override
            public ItemStack.Builder getItem(Player player) {
                return ItemStackCreator.getStack(
                        "<green>Trade",
                        Material.EMERALD,
                        1,
                        "<gray>Send a trade request to <yellow>" + target.getUsername() + "<gray>.",
                        "",
                        "<yellow>Click to trade!"
                );
            }
        });
    }

    @Override
    public void onBottomClick(InventoryPreClickEvent e) {
        e.setCancelled(true);
    }

    @Override
    public boolean allowHotkeying() {
        return false;
    }
}
