package fun.ascent.skyblock.item.items.accessories;

/** Zombie Talisman / Ring / Artifact — reduces damage taken from Undead mobs. */
public final class ZombieAccessories {

    private ZombieAccessories() {
    }

    public static final class Talisman extends AccessoryItem {
        public Talisman() {
            super("ZOMBIE_TALISMAN");
        }
    }

    public static final class Ring extends AccessoryItem {
        public Ring() {
            super("ZOMBIE_RING");
        }
    }

    public static final class Artifact extends AccessoryItem {
        public Artifact() {
            super("ZOMBIE_ARTIFACT");
        }
    }
}
