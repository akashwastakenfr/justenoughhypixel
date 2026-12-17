package fun.ascent.skyblock.hotm.upgrade;

import fun.ascent.skyblock.hotm.HotmUpgrade;
import fun.ascent.skyblock.hotm.Powder;

import java.util.List;
import java.util.Locale;

/** HOTM 10 perk: +0.1 Pristine per level (max +1.0 at level 10). */
public final class MiningMaster extends HotmUpgrade {
    @Override public String id() { return "MINING_MASTER"; }
    @Override public String name() { return "Mining Master"; }
    @Override public int maxLevel() { return 10; }
    @Override public int tierRequirement() { return 10; }
    @Override public Powder powder(int l) { return Powder.GLACIAL; }
    @Override public int cost(int l) { return (int) Math.pow(l + 1, 3.5); }
    @Override public List<String> buildLore(int l) {
        return List.of("<gray>Grants <green>+" + String.format(Locale.ROOT, "%.1f", l * 0.1)
                + " <dark_purple>Pristine<gray>.");
    }
}
