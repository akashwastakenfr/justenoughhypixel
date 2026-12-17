package fun.ascent.skyblock.hotm.upgrade;

import fun.ascent.skyblock.hotm.HotmUpgrade;
import fun.ascent.skyblock.hotm.HotmTree;
import fun.ascent.skyblock.hotm.Powder;
import net.kyori.adventure.text.Component;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;

/**
 * Core of the Mountain (historically Peak of the Mountain). Level 1 is free
 * and grants +1 Pickaxe Ability Level; levels 2-10 cost powder and grant the
 * bonuses shown in the lore. Token rewards at levels 5, 7 and 10 are applied
 * by HotmTree.
 */
public final class PeakOfTheMountain extends HotmUpgrade {
    @Override public String id() { return "PEAK_OF_THE_MOUNTAIN"; }
    @Override public String name() { return "Core of the Mountain"; }
    @Override public int maxLevel() { return 10; }
    @Override public int tierRequirement() { return 5; }
    @Override public boolean freeUnlock() { return true; }

    @Override
    public Powder powder(int l) {
        if (l <= 2) return Powder.MITHRIL;
        if (l <= 6) return Powder.GEMSTONE;
        return Powder.GLACIAL;
    }

    @Override
    public int cost(int l) {
        return switch (l) {
            case 1 -> 50_000;
            case 2 -> 100_000;
            case 3 -> 200_000;
            case 4 -> 300_000;
            case 5 -> 400_000;
            case 6 -> 600_000;
            case 7 -> 750_000;
            case 8 -> 1_000_000;
            case 9 -> 1_250_000;
            default -> 0;
        };
    }

    private static List<String> levelUpLore(int level) {
        return switch (level) {
            case 1 -> List.of("<dark_gray>+ <aqua>1 Pickaxe Ability Level");
            case 2 -> List.of("<dark_gray>+ <green>1 Forge Slot");
            case 3 -> List.of("<dark_gray>+ <green>1 Commission Slot");
            case 4 -> List.of("<dark_gray>+ <dark_green>1 Base Mithril Powder when mining Mithril");
            case 5 -> List.of("<dark_gray>+ <dark_purple>1 Token of the Mountain");
            case 6 -> List.of("<dark_gray>+ <light_purple>2 Base Gemstone Powder when mining Gemstones");
            case 7 -> List.of("<dark_gray>+ <dark_purple>1 Token of the Mountain");
            case 8 -> List.of("<dark_gray>+ <aqua>3 Base Glacial Powder when mining Glacite");
            case 9 -> List.of("<dark_gray>+ <green>10% <gray>chance for Glacite Mineshafts to spawn");
            case 10 -> List.of("<dark_gray>+ <dark_purple>2 Tokens of the Mountain");
            default -> List.of();
        };
    }

    @Override
    public List<String> buildLore(int l) {
        List<String> lore = new ArrayList<>();
        for (int i = 1; i <= l; i++) {
            lore.addAll(levelUpLore(i));
        }
        return lore;
    }

    @Override
    public ItemStack buildItem(HotmTree tree) {
        int level = tree.getLevel(this);
        boolean unlocked = level > 0;
        boolean maxed = level >= maxLevel();

        Material mat = !unlocked ? Material.COAL : maxed ? Material.DIAMOND : Material.EMERALD;
        String nameColor = !unlocked ? "<red>" : maxed ? "<green>" : "<yellow>";

        List<Component> lore = new ArrayList<>();
        lore.add(c("<dark_gray>Level " + level + "<dark_gray>/<gray>" + maxLevel()));
        lore.add(Component.empty());

        if (unlocked) {
            buildLore(level).forEach(line -> lore.add(c(line)));
            if (maxed) {
                lore.add(c("<green><bold>MAX LEVEL"));
            } else {
                lore.add(Component.empty());
                lore.add(c("<gray>Next Level (" + (level + 1) + "):"));
                levelUpLore(level + 1).forEach(line -> lore.add(c(line)));
                lore.add(Component.empty());
                Powder p = powder(level);
                lore.add(c("<gray>Cost: " + p.colorTag() + fmt(cost(level)) + " " + p.displayName()));
                lore.add(c("<yellow>Left-click <gray>to upgrade"));
            }
            lore.add(Component.empty());
            lore.add(tree.isEnabled(this)
                    ? c("<gray>Right-click to <red>disable<gray>!")
                    : c("<gray>Right-click to <green>enable<gray>!"));
        } else {
            lore.add(c("<gray>Locked!"));
            lore.add(Component.empty());
            lore.add(c("<gray>At Level 1:"));
            levelUpLore(1).forEach(line -> lore.add(c(line)));
            lore.add(Component.empty());
            if (tree.getDataLevel() < tierRequirement()) {
                lore.add(c("<red>Requires HOTM Level " + tierRequirement()));
            } else if (!tree.canUnlock(this)) {
                lore.add(c("<red>Requires a prerequisite upgrade"));
            } else {
                lore.add(c("<gray>Cost: <green>FREE <dark_gray>(grants +1 Pickaxe Ability Level)"));
                lore.add(c("<yellow>Click to unlock!"));
            }
        }

        return ItemStack.builder(mat)
                .customName(c(nameColor + "<bold>Core of the Mountain"))
                .lore(lore)
                .build();
    }
}
