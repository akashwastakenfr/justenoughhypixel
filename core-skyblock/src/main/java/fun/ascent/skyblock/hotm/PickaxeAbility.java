package fun.ascent.skyblock.hotm;

import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.text.Component;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;

public abstract class PickaxeAbility extends HotmUpgrade {

    public abstract int cooldownSeconds();
    public abstract void activate(SkyblockPlayer player);

    @Override public final int maxLevel() { return 1; }
    @Override public final Powder powder(int level) { return Powder.MITHRIL; }
    @Override public final int cost(int level) { return 0; }

    @Override
    public ItemStack buildItem(HotmTree tree) {
        int level = tree.getLevel(this);
        boolean selected = id().equals(tree.getActiveAbilityId());

        Material mat = level == 0 ? Material.COAL_BLOCK
                : selected ? Material.DIAMOND_BLOCK
                : Material.EMERALD_BLOCK;
        String nameColor = level == 0 ? "<red>" : selected ? "<green>" : "<yellow>";

        List<Component> lore = new ArrayList<>();
        if (level > 0) {
            buildLore(1).forEach(line -> lore.add(c(line)));
            lore.add(Component.empty());
            lore.add(selected ? c("<dark_green><bold>SELECTED") : c("<yellow>Left-click to select!"));
        } else {
            lore.add(c("<gray>Locked!"));
            lore.add(Component.empty());
            buildLore(1).forEach(line -> lore.add(c(line)));
            lore.add(Component.empty());
            if (tree.getDataLevel() < tierRequirement()) {
                lore.add(c("<red>Requires HOTM Level " + tierRequirement()));
            } else if (!tree.canUnlock(this)) {
                lore.add(c("<red>Requires a prerequisite upgrade"));
            } else {
                lore.add(c("<gray>Cost: <dark_purple>1 Token of the Mountain"));
                lore.add(c("<yellow>Click to unlock!"));
            }
        }

        return ItemStack.builder(mat)
                .customName(c(nameColor + "<bold>" + name()))
                .lore(lore)
                .build();
    }
}
