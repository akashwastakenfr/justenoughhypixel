package fun.ascent.skyblock.item.items.accessories;

/** Intimidation Talisman / Ring / Artifact — low level mobs ignore the player. */
public final class IntimidationAccessories {

    private IntimidationAccessories() {
    }

    public static final class Talisman extends AccessoryItem {
        public Talisman() {
            super("INTIMIDATION_TALISMAN");
        }
    }

    public static final class Ring extends AccessoryItem {
        public Ring() {
            super("INTIMIDATION_RING");
        }
    }

    public static final class Artifact extends AccessoryItem {
        public Artifact() {
            super("INTIMIDATION_ARTIFACT");
        }
    }
}
