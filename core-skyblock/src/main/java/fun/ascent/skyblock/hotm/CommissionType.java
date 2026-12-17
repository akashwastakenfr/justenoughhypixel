package fun.ascent.skyblock.hotm;

import net.minestom.server.item.Material;

/**
 * Simplified Dwarven Mines commissions. All five are completable with the
 * blocks/mobs available in this recreation server; the in-game lore explains
 * the exact simplification for each type.
 */
public enum CommissionType {

    MITHRIL_MINER(
            "MITHRIL_MINER",
            "Mithril Miner",
            Material.PRISMARINE_CRYSTALS,
            40,
            "Mine 40 Mithril Ore",
            "Simplified: any mining block counts."
    ),
    TITANIUM_MINER(
            "TITANIUM_MINER",
            "Titanium Miner",
            Material.IRON_INGOT,
            8,
            "Mine 8 Titanium Ore",
            "Simplified: ore blocks count; Titanium Insanium",
            "procs also convert Mithril into Titanium progress."
    ),
    GOBLIN_SLAYER(
            "GOBLIN_SLAYER",
            "Goblin Slayer",
            Material.GOLDEN_SWORD,
            12,
            "Slay 12 Goblins",
            "Simplified: any hostile mob counts."
    ),
    REDSTONE_MINER(
            "REDSTONE_MINER",
            "Redstone Miner",
            Material.REDSTONE,
            20,
            "Mine 20 Redstone Ore",
            "Simplified: ore blocks count."
    ),
    POWDER_GHAST(
            "POWDER_GHAST",
            "Powder Ghast",
            Material.GHAST_TEAR,
            4,
            "Defeat 4 Powder Ghasts",
            "Simplified: any hostile mob counts."
    );

    private final String id;
    private final String displayName;
    private final Material icon;
    private final int target;
    private final String objective;
    private final String[] notes;

    CommissionType(String id, String displayName, Material icon, int target,
                   String objective, String... notes) {
        this.id = id;
        this.displayName = displayName;
        this.icon = icon;
        this.target = target;
        this.objective = objective;
        this.notes = notes;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public Material icon() {
        return icon;
    }

    public int target() {
        return target;
    }

    public String objective() {
        return objective;
    }

    public String[] notes() {
        return notes;
    }

    public static CommissionType byId(String id) {
        if (id == null) return null;
        for (CommissionType type : values()) {
            if (type.id.equalsIgnoreCase(id)) return type;
        }
        return null;
    }

    /** Base HOTM XP for a Dwarven Mines commission at the given HOTM tier. */
    public static int hotmXpReward(int hotmLevel) {
        if (hotmLevel <= 1) return 100;
        if (hotmLevel == 2) return 200;
        return 400;
    }

    /** Mithril Powder reward (500 base, 1,000 at HOTM 10+). */
    public static int mithrilPowderReward(int hotmLevel) {
        return hotmLevel >= 10 ? 1_000 : 500;
    }

    /** Mining XP reward (5,000 at HOTM 1 scaling to 9,500 at HOTM 10). */
    public static double miningXpReward(int hotmLevel) {
        int tier = Math.max(1, Math.min(10, hotmLevel));
        return 5_000.0 + (tier - 1) * 500.0;
    }

    /** Coin reward (1,000 at HOTM 1 scaling to 3,250 at HOTM 10). */
    public static double coinsReward(int hotmLevel) {
        int tier = Math.max(1, Math.min(10, hotmLevel));
        return 1_000.0 + (tier - 1) * 250.0;
    }
}
