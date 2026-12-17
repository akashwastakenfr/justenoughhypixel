package fun.ascent.skyblock.accessories;

/**
 * Accessory Bag capacity tiers. Default bag holds 3 accessories; each upgrade
 * adds 6 more slots (3/9/15/21/27/33/39/45).
 */
public enum AccessoryBagTier {
    SMALL(0, "Small Accessory Bag", 3, 10_000),
    MEDIUM(1, "Medium Accessory Bag", 9, 50_000),
    LARGE(2, "Large Accessory Bag", 15, 250_000),
    GREATER(3, "Greater Accessory Bag", 21, 1_000_000),
    GRAND(4, "Grand Accessory Bag", 27, 2_500_000),
    GIANT(5, "Giant Accessory Bag", 33, 5_000_000),
    MEGA(6, "Mega Accessory Bag", 39, 10_000_000),
    HUGE(7, "Huge Accessory Bag", 45, 0);

    private final int tier;
    private final String displayName;
    private final int slots;
    private final double costToNext;

    AccessoryBagTier(int tier, String displayName, int slots, double costToNext) {
        this.tier = tier;
        this.displayName = displayName;
        this.slots = slots;
        this.costToNext = costToNext;
    }

    public int tier() {
        return tier;
    }

    public String displayName() {
        return displayName;
    }

    public int slots() {
        return slots;
    }

    /** Coin cost to upgrade from this tier to the next one (0 at max tier). */
    public double costToNext() {
        return costToNext;
    }

    public AccessoryBagTier next() {
        AccessoryBagTier[] values = values();
        return ordinal() + 1 < values.length ? values[ordinal() + 1] : null;
    }

    public static AccessoryBagTier fromTier(int tier) {
        AccessoryBagTier[] values = values();
        int clamped = Math.max(0, Math.min(values.length - 1, tier));
        return values[clamped];
    }

    public static int maxTier() {
        return values().length - 1;
    }
}
