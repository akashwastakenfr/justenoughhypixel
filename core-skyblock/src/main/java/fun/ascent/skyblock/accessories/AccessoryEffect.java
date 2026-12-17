package fun.ascent.skyblock.accessories;

/**
 * Special (non-stat) effects granted by accessories while they are carried
 * in the inventory or stored in the Accessory Bag.
 */
public enum AccessoryEffect {
    NONE,
    /** Reduces damage taken from Undead mobs by {@code effectValue} percent. */
    UNDEAD_DAMAGE_REDUCTION,
    /** Mobs at or below {@code effectValue} level no longer target the player. */
    INTIMIDATION,
    /** Immune to fire damage. */
    FIRE_IMMUNITY,
    /** Immune to most lava damage. */
    LAVA_IMMUNITY,
    /** Permanent Night Vision I. */
    NIGHT_VISION,
    /** Grants {@code effectValue} Defense, Strength and Intelligence per summoned bat. */
    BAT_PERSON
}
