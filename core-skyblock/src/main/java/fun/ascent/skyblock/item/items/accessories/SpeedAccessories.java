package fun.ascent.skyblock.item.items.accessories;

/** Speed Talisman (+1 Speed) / Ring (+3) / Artifact (+5). */
public final class SpeedAccessories {

    private SpeedAccessories() {
    }

    public static final class Talisman extends AccessoryItem {
        public Talisman() {
            super("SPEED_TALISMAN");
        }
    }

    public static final class Ring extends AccessoryItem {
        public Ring() {
            super("SPEED_RING");
        }
    }

    public static final class Artifact extends AccessoryItem {
        public Artifact() {
            super("SPEED_ARTIFACT");
        }
    }
}
