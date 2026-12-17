package fun.ascent.skyblock.item.items.accessories;

/** Healing Talisman (+2 Vitality) / Healing Ring (+4 Vitality). */
public final class HealingAccessories {

    private HealingAccessories() {
    }

    public static final class Talisman extends AccessoryItem {
        public Talisman() {
            super("HEALING_TALISMAN");
        }
    }

    public static final class Ring extends AccessoryItem {
        public Ring() {
            super("HEALING_RING");
        }
    }
}
