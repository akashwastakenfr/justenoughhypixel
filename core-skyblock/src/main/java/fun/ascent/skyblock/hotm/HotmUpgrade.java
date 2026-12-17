package fun.ascent.skyblock.hotm;

import fun.ascent.common.StringUtility;
import net.kyori.adventure.text.Component;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;

public abstract class HotmUpgrade {

    public abstract String id();
    public abstract String name();
    public abstract int maxLevel();
    public abstract int tierRequirement();
    public abstract Powder powder(int level);
    public abstract int cost(int level);
    public abstract List<String> buildLore(int level);

    public List<Class<? extends HotmUpgrade>> prerequisites() {
        return List.of();
    }

    /** Core of the Mountain is unlocked for free (and grants +1 Token at level 1). */
    public boolean freeUnlock() {
        return false;
    }

    public ItemStack buildItem(HotmTree tree) {
        int level = tree.getLevel(this);
        boolean unlocked = level > 0;
        boolean maxed = level >= maxLevel();

        Material mat = !unlocked ? Material.COAL : maxed ? Material.DIAMOND : Material.EMERALD;
        String nameColor = !unlocked ? "<red>" : maxed ? "<green>" : "<yellow>";

        List<Component> lore = new ArrayList<>();
        if (maxLevel() > 1) {
            lore.add(c("<dark_gray>Level " + level + "<dark_gray>/<gray>" + maxLevel()));
            lore.add(Component.empty());
        }

        if (unlocked) {
            buildLore(level).forEach(line -> lore.add(c(line)));
            if (maxed) {
                lore.add(c("<green><bold>MAX LEVEL"));
            } else {
                lore.add(Component.empty());
                lore.add(c("<gray>Next Level (" + (level + 1) + "):"));
                List<String> currentLore = buildLore(level);
                List<String> nextLore = buildLore(level + 1);
                for (int i = 0; i < nextLore.size(); i++) {
                    if (i >= currentLore.size() || !nextLore.get(i).equals(currentLore.get(i))) {
                        lore.add(c(nextLore.get(i)));
                    }
                }
                lore.add(Component.empty());
                Powder p = powder(level);
                lore.add(c("<gray>Cost: " + p.colorTag() + fmt(cost(level)) + " " + p.displayName()));
                lore.add(c("<yellow>Left-click <gray>to upgrade"
                        + (maxLevel() - level > 1 ? " <dark_gray>(Shift: buy up to 10)" : "")));
            }
            lore.add(Component.empty());
            lore.add(tree.isEnabled(this)
                    ? c("<gray>Right-click to <red>disable<gray>!")
                    : c("<gray>Right-click to <green>enable<gray>!"));
        } else {
            lore.add(c("<gray>Locked!"));
            lore.add(Component.empty());
            lore.add(c("<gray>At Level 1:"));
            buildLore(1).forEach(line -> lore.add(c(line)));
            lore.add(Component.empty());
            if (tree.getDataLevel() < tierRequirement()) {
                lore.add(c("<red>Requires HOTM Level " + tierRequirement()));
            } else if (!tree.canUnlock(this)) {
                lore.add(c("<red>Requires a prerequisite upgrade"));
            } else if (freeUnlock()) {
                lore.add(c("<gray>Cost: <green>FREE"));
                lore.add(c("<yellow>Click to unlock!"));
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

    protected static Component c(String miniMessage) {
        return StringUtility.text(miniMessage);
    }

    protected static String fmt(int n) {
        return String.format("%,d", n);
    }
}
