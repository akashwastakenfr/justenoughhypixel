package fun.ascent.skyblock.pets;

import fun.ascent.skyblock.item.Rarity;

/** A single pet owned by a player: type + rarity + total accumulated XP. */
public final class OwnedPet {

    private final PetType type;
    private final Rarity rarity;
    private volatile double xp;

    public OwnedPet(PetType type, Rarity rarity, double xp) {
        this.type = type;
        this.rarity = rarity;
        this.xp = clampXp(type, rarity, xp);
    }

    /** Stable persistence / active-pet key, e.g. {@code ENDER_DRAGON:LEGENDARY}. */
    public static String key(PetType type, Rarity rarity) {
        return type.name() + ":" + rarity.name();
    }

    public String key() {
        return key(type, rarity);
    }

    private static double clampXp(PetType type, Rarity rarity, double value) {
        if (Double.isNaN(value) || value < 0) return 0.0;
        return Math.min(value, PetXpTable.maxXp(type, rarity));
    }

    public PetType getType() {
        return type;
    }

    public Rarity getRarity() {
        return rarity;
    }

    public double getXp() {
        return xp;
    }

    public synchronized void setXp(double value) {
        this.xp = clampXp(type, rarity, value);
    }

    public synchronized void addXp(double amount) {
        if (amount <= 0 || Double.isNaN(amount)) return;
        setXp(this.xp + amount);
    }

    /** Current level (1..maxLevel, Golden Dragon max level is 200). */
    public int getLevel() {
        return PetXpTable.levelFor(type, rarity, xp);
    }

    public int getMaxLevel() {
        return type.getMaxLevel();
    }

    public boolean isMaxLevel() {
        return getLevel() >= type.getMaxLevel();
    }

    /** True for a Golden Dragon Egg below level 100. */
    public boolean isEgg() {
        return type.isEgg(getLevel());
    }

    /** Progress towards the next level in [0, 1]; 1.0 at max level. */
    public double getProgress() {
        return PetXpTable.progress(type, rarity, xp);
    }

    public double getXpIntoLevel() {
        return PetXpTable.xpIntoLevel(type, rarity, xp);
    }

    public double getXpForNext() {
        return PetXpTable.xpForNext(type, rarity, xp);
    }

    public String getItemDisplayName() {
        return type.itemDisplayName(getLevel());
    }
}
