package fun.ascent.skyblock.dungeon;

import net.minestom.server.entity.EntityType;

/**
 * Per-floor scaling for Catacombs mobs, bosses, and completion rewards.
 */
final class DungeonBalance {

    private static final double[] BASE_HEALTH = {80, 300, 900, 2500, 6000, 14000, 32000, 70000};
    private static final double[] BASE_DAMAGE = {15, 40, 80, 150, 280, 500, 850, 1400};
    private static final double[] BASE_SPEED = {70, 72, 75, 78, 80, 82, 85, 88};
    private static final double[] BASE_COINS = {5, 15, 40, 100, 250, 600, 1500, 3500};
    private static final double[] BASE_XP = {8, 20, 50, 120, 300, 700, 1600, 3500};
    private static final int[] BASE_LEVEL = {5, 15, 30, 50, 75, 100, 150, 200};
    private static final double[] COMPLETION_XP = {100, 250, 600, 1400, 3000, 6500, 14000, 30000};
    private static final double[] COMPLETION_COINS = {200, 500, 1200, 3000, 7000, 15000, 35000, 80000};

    /** Star marker used on named Catacombs mobs (Hypixel-style ✯). */
    static final String STAR = "\u272F";

    private DungeonBalance() {}

    static int index(DungeonFloor floor) {
        return switch (floor) {
            case ENTRANCE -> 0;
            case FLOOR_1, MASTER_1 -> 1;
            case FLOOR_2, MASTER_2 -> 2;
            case FLOOR_3, MASTER_3 -> 3;
            case FLOOR_4, MASTER_4 -> 4;
            case FLOOR_5, MASTER_5 -> 5;
            case FLOOR_6, MASTER_6 -> 6;
            case FLOOR_7, MASTER_7 -> 7;
        };
    }

    static double masterHealth(DungeonFloor floor) { return floor.isMasterMode() ? 2.0 : 1.0; }
    static double masterDamage(DungeonFloor floor) { return floor.isMasterMode() ? 1.5 : 1.0; }
    static double masterReward(DungeonFloor floor) { return floor.isMasterMode() ? 1.5 : 1.0; }

    static double mobHealth(DungeonFloor floor, boolean boss) {
        double h = BASE_HEALTH[index(floor)] * masterHealth(floor);
        return boss ? h * 6.0 : h;
    }

    static double mobDamage(DungeonFloor floor, boolean boss) {
        double d = BASE_DAMAGE[index(floor)] * masterDamage(floor);
        return boss ? d * 1.6 : d;
    }

    static double mobSpeed(DungeonFloor floor) {
        return BASE_SPEED[index(floor)];
    }

    static double mobCoins(DungeonFloor floor, boolean boss) {
        double c = BASE_COINS[index(floor)] * masterReward(floor);
        return boss ? c * 20.0 : c;
    }

    static double mobXp(DungeonFloor floor, boolean boss) {
        double x = BASE_XP[index(floor)] * masterReward(floor);
        return boss ? x * 12.0 : x;
    }

    static int mobLevel(DungeonFloor floor, boolean boss) {
        int lvl = BASE_LEVEL[index(floor)] + (floor.isMasterMode() ? 100 : 0);
        return boss ? lvl + 20 : lvl;
    }

    static double completionXp(DungeonFloor floor) {
        return COMPLETION_XP[index(floor)] * masterReward(floor);
    }

    static double completionCoins(DungeonFloor floor) {
        return COMPLETION_COINS[index(floor)] * masterReward(floor);
    }

    static int recommendedMobs(DungeonFloor floor) {
        return index(floor) + 2;
    }

    /** Room mob roster per floor, modelled on Hypixel Catacombs mob lists. */
    static MobTemplate[] mobTemplates(DungeonFloor floor) {
        return switch (floor) {
            case ENTRANCE -> new MobTemplate[]{
                    new MobTemplate(EntityType.ZOMBIE, "Crypt Undead", "UNDEAD"),
                    new MobTemplate(EntityType.SKELETON, "Undead Skeleton", "SKELETAL"),
                    new MobTemplate(EntityType.SKELETON, "Scared Skeleton", "SKELETAL"),
                    new MobTemplate(EntityType.ZOMBIE, "Crypt Lurker", "UNDEAD")
            };
            case FLOOR_1, MASTER_1 -> new MobTemplate[]{
                    new MobTemplate(EntityType.ZOMBIE, "Zombie Grunt", "UNDEAD"),
                    new MobTemplate(EntityType.SKELETON, "Skeleton Grunt", "SKELETAL"),
                    new MobTemplate(EntityType.SKELETON, "Sniper", "SKELETAL"),
                    new MobTemplate(EntityType.ZOMBIE, "Crypt Undead", "UNDEAD"),
                    new MobTemplate(EntityType.ZOMBIE, "Crypt Lurker", "UNDEAD"),
                    new MobTemplate(EntityType.SKELETON, "Scared Skeleton", "SKELETAL")
            };
            case FLOOR_2, MASTER_2 -> new MobTemplate[]{
                    new MobTemplate(EntityType.ZOMBIE, "Zombie Soldier", "UNDEAD"),
                    new MobTemplate(EntityType.ZOMBIE, "Zombie Knight", "UNDEAD"),
                    new MobTemplate(EntityType.SKELETON, "Skeleton Soldier", "SKELETAL"),
                    new MobTemplate(EntityType.SKELETON, "Sniper", "SKELETAL"),
                    new MobTemplate(EntityType.SPIDER, "Cellar Spider", "ARTHROPOD"),
                    new MobTemplate(EntityType.SPIDER, "Lonely Spider", "ARTHROPOD"),
                    new MobTemplate(EntityType.ZOMBIE, "Crypt Lurker", "UNDEAD"),
                    new MobTemplate(EntityType.SKELETON, "Scared Skeleton", "SKELETAL")
            };
            case FLOOR_3, MASTER_3 -> new MobTemplate[]{
                    new MobTemplate(EntityType.ZOMBIE, "Zombie Soldier", "UNDEAD"),
                    new MobTemplate(EntityType.SKELETON, "Skeleton Master", "SKELETAL"),
                    new MobTemplate(EntityType.WITHER_SKELETON, "Crypt Dreadlord", "WITHER"),
                    new MobTemplate(EntityType.WITHER_SKELETON, "Withermancer", "WITHER"),
                    new MobTemplate(EntityType.SKELETON, "Skeleton Soldier", "SKELETAL"),
                    new MobTemplate(EntityType.ZOMBIE, "Crypt Souleater", "UNDEAD"),
                    new MobTemplate(EntityType.ZOMBIE, "Zombie Knight", "UNDEAD")
            };
            case FLOOR_4, MASTER_4 -> new MobTemplate[]{
                    new MobTemplate(EntityType.ZOMBIE, "Super Tank Zombie", "UNDEAD"),
                    new MobTemplate(EntityType.ZOMBIE, "Tank Zombie", "UNDEAD"),
                    new MobTemplate(EntityType.SKELETON, "Skeleton Master", "SKELETAL"),
                    new MobTemplate(EntityType.SKELETON, "Super Archer", "SKELETAL"),
                    new MobTemplate(EntityType.SKELETON, "Sniper", "SKELETAL"),
                    new MobTemplate(EntityType.WITHER_SKELETON, "Crypt Dreadlord", "WITHER"),
                    new MobTemplate(EntityType.ZOMBIE, "Zombie Soldier", "UNDEAD")
            };
            case FLOOR_5, MASTER_5 -> new MobTemplate[]{
                    new MobTemplate(EntityType.ZOMBIE, "Super Tank Zombie", "UNDEAD"),
                    new MobTemplate(EntityType.SKELETON, "Super Archer", "SKELETAL"),
                    new MobTemplate(EntityType.ENDERMAN, "Fel", "ENDER"),
                    new MobTemplate(EntityType.ZOMBIE, "Zombie Commander", "UNDEAD"),
                    new MobTemplate(EntityType.SKELETON, "Skeleton Master", "SKELETAL"),
                    new MobTemplate(EntityType.WITHER_SKELETON, "Withermancer", "WITHER"),
                    new MobTemplate(EntityType.WITHER_SKELETON, "Crypt Dreadlord", "WITHER"),
                    new MobTemplate(EntityType.SKELETON, "Sniper", "SKELETAL")
            };
            case FLOOR_6, MASTER_6 -> new MobTemplate[]{
                    new MobTemplate(EntityType.SKELETON, "Skeletor", "SKELETAL"),
                    new MobTemplate(EntityType.SKELETON, "Skeletor Prime", "SKELETAL"),
                    new MobTemplate(EntityType.SKELETON, "Super Archer", "SKELETAL"),
                    new MobTemplate(EntityType.WITHER_SKELETON, "Withermancer", "WITHER"),
                    new MobTemplate(EntityType.ZOMBIE, "Zombie Commander", "UNDEAD"),
                    new MobTemplate(EntityType.SKELETON, "Skeleton Master", "SKELETAL"),
                    new MobTemplate(EntityType.WITHER_SKELETON, "Crypt Dreadlord", "WITHER"),
                    new MobTemplate(EntityType.ZOMBIE, "Super Tank Zombie", "UNDEAD")
            };
            case FLOOR_7, MASTER_7 -> new MobTemplate[]{
                    new MobTemplate(EntityType.WITHER_SKELETON, "Withermancer", "WITHER"),
                    new MobTemplate(EntityType.ZOMBIE, "Zombie Commander", "UNDEAD"),
                    new MobTemplate(EntityType.ZOMBIE, "Zombie Lord", "UNDEAD"),
                    new MobTemplate(EntityType.SKELETON, "Skeleton Master", "SKELETAL"),
                    new MobTemplate(EntityType.SKELETON, "Skeleton Lord", "SKELETAL"),
                    new MobTemplate(EntityType.SKELETON, "Super Archer", "SKELETAL"),
                    new MobTemplate(EntityType.SKELETON, "Skeletor", "SKELETAL"),
                    new MobTemplate(EntityType.WITHER_SKELETON, "Crypt Dreadlord", "WITHER"),
                    new MobTemplate(EntityType.ZOMBIE, "Super Tank Zombie", "UNDEAD")
            };
        };
    }

    /** Minibosses that can appear in MINIBOSS rooms for a floor. */
    static MobTemplate[] minibossTemplates(DungeonFloor floor) {
        int idx = index(floor);
        MobTemplate lost = new MobTemplate(EntityType.ZOMBIE, "Lost Adventurer", "UNDEAD");
        MobTemplate archaeologist = new MobTemplate(EntityType.ZOMBIE, "Angry Archaeologist", "UNDEAD");
        MobTemplate frozen = new MobTemplate(EntityType.STRAY, "Frozen Adventurer", "SKELETAL");
        MobTemplate shadow = new MobTemplate(EntityType.WITHER_SKELETON, "Shadow Assassin", "WITHER");
        MobTemplate midas = new MobTemplate(EntityType.ZOMBIE_VILLAGER, "King Midas", "UNDEAD");
        if (idx <= 0) return new MobTemplate[]{lost};
        if (idx == 1) return new MobTemplate[]{lost, archaeologist};
        if (idx == 2) return new MobTemplate[]{lost, archaeologist, frozen};
        if (idx == 3) return new MobTemplate[]{lost, archaeologist, frozen, shadow};
        return new MobTemplate[]{lost, archaeologist, frozen, shadow, midas};
    }

    static MobTemplate minibossFor(DungeonFloor floor, int seed) {
        MobTemplate[] pool = minibossTemplates(floor);
        return pool[Math.floorMod(seed, pool.length)];
    }

    static EntityType bossType(DungeonFloor floor) {
        return switch (floor) {
            case ENTRANCE -> EntityType.SKELETON;
            case FLOOR_1, MASTER_1, FLOOR_3, MASTER_3, FLOOR_5, MASTER_5 -> EntityType.ZOMBIE;
            case FLOOR_2, MASTER_2 -> EntityType.ZOMBIE_VILLAGER;
            case FLOOR_4, MASTER_4 -> EntityType.SPIDER;
            case FLOOR_6, MASTER_6, FLOOR_7, MASTER_7 -> EntityType.WITHER_SKELETON;
        };
    }

    /** Number of sequential boss phases (Floor VII has the four Wither Lords). */
    static int bossPhaseCount(DungeonFloor floor) {
        return (floor == DungeonFloor.FLOOR_7 || floor == DungeonFloor.MASTER_7) ? 4 : 1;
    }

    /** Name of the boss for the given phase index. */
    static String bossPhaseName(DungeonFloor floor, int phase) {
        if (floor == DungeonFloor.FLOOR_7 || floor == DungeonFloor.MASTER_7) {
            return switch (Math.floorMod(phase, 4)) {
                case 0 -> "Maxor";
                case 1 -> "Storm";
                case 2 -> "Goldor";
                default -> "Necron";
            };
        }
        return bossName(floor);
    }

    /** Overview name shown in menus/welcome messages. */
    static String bossOverviewName(DungeonFloor floor) {
        if (floor == DungeonFloor.FLOOR_7 || floor == DungeonFloor.MASTER_7) {
            return "Maxor, Storm, Goldor and Necron";
        }
        return bossName(floor);
    }

    static String bossName(DungeonFloor floor) {
        return switch (floor) {
            case ENTRANCE -> "The Watcher";
            case FLOOR_1, MASTER_1 -> "Bonzo";
            case FLOOR_2, MASTER_2 -> "Scarf";
            case FLOOR_3, MASTER_3 -> "The Professor";
            case FLOOR_4, MASTER_4 -> "Thorn";
            case FLOOR_5, MASTER_5 -> "Livid";
            case FLOOR_6, MASTER_6 -> "Sadan";
            case FLOOR_7, MASTER_7 -> "Maxor";
        };
    }

    record MobTemplate(EntityType type, String name, String category) {}
}
