package fun.ascent.skyblock.slayer;

import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Zombie / Spider / Wolf Slayer lines with exact Hypixel SkyBlock 0.28 values.
 * Sources: hypixelskyblock.minecraft.wiki (Zombie/Spider/Wolf Slayer, Revenant
 * Horror, Tarantula Broodfather, Sven Packmaster) and R3 core-systems research.
 */
public enum SlayerType {
    ZOMBIE(
            "zombie", "Zombie Slayer", "Revenant Horror", "Abhorrent Zombie stuck between life and death for an eternity.",
            "<green>", Material.ZOMBIE_HEAD, "ZOMBIE_HEAD",
            new long[]{5, 15, 200, 1_000, 5_000, 20_000, 100_000, 400_000, 1_000_000},
            new String[]{"Noob", "Novice", "Skilled", "Destroyer", "Bulldozer", "Savage", "Deathripper", "Necromancer", "Grim Reaper"},
            new int[]{15, 25, 35, 50, 75, 100, 125, 150, 150}
    ),
    SPIDER(
            "spider", "Spider Slayer", "Tarantula Broodfather", "Monstrous Spider who poisons and devours its victims.",
            "<red>", Material.SPIDER_EYE, "SPIDER_EYE",
            new long[]{5, 25, 200, 1_000, 5_000, 20_000, 100_000, 400_000, 1_000_000},
            new String[]{"Noob", "Novice", "Skilled", "Destroyer", "Bulldozer", "Savage", "Pest Control Genius", "Tarantula Exterminator", "Spider Annihilator"},
            new int[]{15, 25, 35, 50, 75, 100, 125, 150, 150}
    ),
    WOLF(
            "wolf", "Wolf Slayer", "Sven Packmaster", "Rabid Wolf genetically modified by a famous mad scientist. Eats bones and flesh.",
            "<white>", Material.BONE, "BONE",
            new long[]{10, 30, 250, 1_500, 5_000, 20_000, 100_000, 400_000, 1_000_000},
            new String[]{"Noob", "Novice", "Skilled", "Destroyer", "Bulldozer", "Savage", "King Hunter", "Pack Leader", "Alpha Wolf"},
            new int[]{15, 25, 35, 50, 75, 100, 125, 150, 150}
    );

    public static final int MAX_LEVEL = 9;
    public static final int MAX_TIER = 5;

    private static final Map<SlayerType, SlayerTier[]> TIERS = new EnumMap<>(SlayerType.class);
    private static final Map<SlayerType, List<SlayerDrop>> DROPS = new EnumMap<>(SlayerType.class);
    private static final Map<SlayerType, Map<Stats, Double>[]> LEVEL_STATS = new EnumMap<>(SlayerType.class);
    private static final Map<SlayerType, String[]> LEVEL_REWARDS_TEXT = new EnumMap<>(SlayerType.class);

    static {
        TIERS.put(ZOMBIE, zombieTiers());
        TIERS.put(SPIDER, spiderTiers());
        TIERS.put(WOLF, wolfTiers());
        DROPS.put(ZOMBIE, zombieDrops());
        DROPS.put(SPIDER, spiderDrops());
        DROPS.put(WOLF, wolfDrops());
        initLevelStats();
    }

    private final String id;
    private final String displayName;
    private final String bossName;
    private final String description;
    private final String color;
    private final Material iconMaterial;
    private final String iconTexture;
    private final long[] xpThresholds;
    private final String[] ranks;
    private final int[] skyblockXpRewards;

    SlayerType(String id, String displayName, String bossName, String description, String color,
               Material iconMaterial, String iconTexture, long[] xpThresholds, String[] ranks,
               int[] skyblockXpRewards) {
        this.id = id;
        this.displayName = displayName;
        this.bossName = bossName;
        this.description = description;
        this.color = color;
        this.iconMaterial = iconMaterial;
        this.iconTexture = iconTexture;
        this.xpThresholds = xpThresholds;
        this.ranks = ranks;
        this.skyblockXpRewards = skyblockXpRewards;
    }

    public String id() { return id; }
    public String displayName() { return displayName; }
    public String bossName() { return bossName; }
    public String description() { return description; }
    public String color() { return color; }
    public Material iconMaterial() { return iconMaterial; }
    public String iconTexture() { return iconTexture; }

    public SlayerTier tier(int tier) {
        if (tier < 1 || tier > MAX_TIER) throw new IllegalArgumentException("tier out of range: " + tier);
        return TIERS.get(this)[tier - 1];
    }

    public SlayerTier[] tiers() {
        return TIERS.get(this).clone();
    }

    public List<SlayerDrop> drops() {
        return DROPS.get(this);
    }

    public int levelFor(long xp) {
        int level = 0;
        for (int i = 0; i < xpThresholds.length; i++) {
            if (xp >= xpThresholds[i]) level = i + 1;
            else break;
        }
        return level;
    }

    public long xpForLevel(int level) {
        if (level <= 0) return 0L;
        return xpThresholds[Math.min(level, MAX_LEVEL) - 1];
    }

    public String rank(int level) {
        if (level <= 0) return "None";
        return ranks[Math.min(level, MAX_LEVEL) - 1];
    }

    public String romanLevel(int level) {
        return switch (Math.clamp(level, 0, MAX_LEVEL)) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            case 6 -> "VI";
            case 7 -> "VII";
            case 8 -> "VIII";
            case 9 -> "IX";
            default -> "0";
        };
    }

    /** XP gained within the current level / XP needed for next level. */
    public long xpIntoLevel(long xp, int level) {
        long base = level <= 0 ? 0L : xpThresholds[Math.min(level, MAX_LEVEL) - 1];
        return Math.max(0L, xp - base);
    }

    public long levelSpan(int level) {
        if (level >= MAX_LEVEL) return 0L;
        long prev = level <= 0 ? 0L : xpThresholds[level - 1];
        return xpThresholds[level] - prev;
    }

    public int skyblockXpReward(int level) {
        if (level < 1 || level > MAX_LEVEL) return 0;
        return skyblockXpRewards[level - 1];
    }

    @SuppressWarnings("unchecked")
    public Map<Stats, Double> statRewardForLevel(int level) {
        if (level < 1 || level > MAX_LEVEL) return Map.of();
        Map<Stats, Double>[] table = LEVEL_STATS.get(this);
        return table[level - 1];
    }

    public String[] rewardTextForLevel(int level) {
        if (level < 1 || level > MAX_LEVEL) return new String[0];
        return LEVEL_REWARDS_TEXT.get(this)[level - 1];
    }

    public Map<Stats, Double> totalStatsForLevel(int level) {
        Map<Stats, Double> total = new EnumMap<>(Stats.class);
        for (int lvl = 1; lvl <= Math.min(level, MAX_LEVEL); lvl++) {
            statRewardForLevel(lvl).forEach((stat, amount) -> total.merge(stat, amount, Double::sum));
        }
        return total;
    }

    /** Wolf Slayer's "Magic Find on Sven Packmaster" is boss-specific, not global Magic Find. */
    public int bossMagicFind(int level) {
        if (this != WOLF) return 0;
        int total = 0;
        for (int lvl = 1; lvl <= Math.min(level, MAX_LEVEL); lvl++) {
            if (lvl <= 7) total += 1;
            else if (lvl == 8) total += 1;
            else total += 2;
        }
        return total;
    }

    /** One-time Global Combat Wisdom from unique boss tier clears (T1-3: +1, T4-5: +2). */
    public int combatWisdomForHighestTier(int highestTier) {
        int total = 0;
        for (int t = 1; t <= Math.min(highestTier, MAX_TIER); t++) {
            total += t <= 3 ? 1 : 2;
        }
        return total;
    }

    public static SlayerType parse(String input) {
        if (input == null) return null;
        String normalized = input.trim().toLowerCase(java.util.Locale.ROOT);
        return switch (normalized) {
            case "zombie", "revenant", "rev", "z" -> ZOMBIE;
            case "spider", "tarantula", "tara", "s" -> SPIDER;
            case "wolf", "sven", "w" -> WOLF;
            default -> null;
        };
    }

    // ------------------------------------------------------------------
    // Level rewards (permanent stats + SBXP + item unlocks/gifts)
    // ------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private static void initLevelStats() {
        for (SlayerType type : values()) {
            Map<Stats, Double>[] table = new Map[MAX_LEVEL];
            String[][] texts = new String[MAX_LEVEL][];
            switch (type) {
                case ZOMBIE -> {
                    table[0] = stats(Stats.HEALTH, 2);
                    table[1] = stats(Stats.HEALTH, 2);
                    table[2] = stats(Stats.HEALTH, 3);
                    table[3] = stats(Stats.HEALTH, 3);
                    table[4] = stats(Stats.HEALTH, 4);
                    table[5] = stats(Stats.HEALTH, 4);
                    table[6] = stats(Stats.HEALTH, 5);
                    table[7] = stats(Stats.HEALTH, 5, Stats.HEALTH_REGEN, 30);
                    table[8] = stats(Stats.HEALTH, 6);
                    texts[0] = new String[]{"+2 Health", "+15 SkyBlock XP", "Wand of Healing recipe"};
                    texts[1] = new String[]{"+2 Health", "+25 SkyBlock XP", "Zombie Ring, Revenant Viscera, Small Slayer Sack"};
                    texts[2] = new String[]{"+3 Health", "+35 SkyBlock XP", "1 Undead Catalyst", "Revenant Falchion, Wand of Mending, Crystallized Heart"};
                    texts[3] = new String[]{"+3 Health", "+50 SkyBlock XP", "Revenant Leggings/Boots, Travel Scroll to Hub Crypts"};
                    texts[4] = new String[]{"+4 Health", "+75 SkyBlock XP", "1 Revenant Minion I", "Devour Ring, Revenant Chestplate, Voodoo Doll"};
                    texts[5] = new String[]{"+4 Health", "+100 SkyBlock XP", "1 Revenant Catalyst", "Wand of Restoration, Revived Heart, Reaper Falchion"};
                    texts[6] = new String[]{"+5 Health", "+125 SkyBlock XP", "Zombie Artifact, Reaper Mask, Reaper Scythe, Wand of Atonement, Reaper Armor"};
                    texts[7] = new String[]{"+5 Health", "+30 Health Regen", "+150 SkyBlock XP", "Reaper Orb, Halberd of the Shredded, Warden Helmet"};
                    texts[8] = new String[]{"+6 Health", "+150 SkyBlock XP", "Reaper Gem", "Revenant Minion XII Upgrade Stone"};
                }
                case SPIDER -> {
                    table[0] = stats(Stats.CRITICAL_DAMAGE, 1);
                    table[1] = stats(Stats.CRITICAL_DAMAGE, 1);
                    table[2] = stats(Stats.CRITICAL_DAMAGE, 1);
                    table[3] = stats(Stats.CRITICAL_DAMAGE, 1);
                    table[4] = stats(Stats.CRITICAL_DAMAGE, 2);
                    table[5] = stats(Stats.CRITICAL_DAMAGE, 2);
                    table[6] = stats(Stats.CRITICAL_DAMAGE, 2);
                    table[7] = stats(Stats.CRITICAL_DAMAGE, 3, Stats.ALCHEMY_WISDOM, 5);
                    table[8] = stats(Stats.CRITICAL_DAMAGE, 3);
                    texts[0] = new String[]{"+1 Crit Damage", "+15 SkyBlock XP", "Spider Ring recipe"};
                    texts[1] = new String[]{"+1 Crit Damage", "+25 SkyBlock XP", "Recluse Fang, Tarantula Silk"};
                    texts[2] = new String[]{"+1 Crit Damage", "+35 SkyBlock XP", "Medium Slayer Sack"};
                    texts[3] = new String[]{"+1 Crit Damage", "+50 SkyBlock XP", "Tarantula Armor, Tarantula Fang"};
                    texts[4] = new String[]{"+2 Crit Damage", "+75 SkyBlock XP", "1 Tarantula Minion I", "Spider Shortbow"};
                    texts[5] = new String[]{"+2 Crit Damage", "+100 SkyBlock XP", "Scorpion Foil, Spider Artifact, Flycatcher recipe"};
                    texts[6] = new String[]{"+2 Crit Damage", "+125 SkyBlock XP", "Survivor Cube, Mosquito Shortbow, Tarantula Ring, Primordial Armor"};
                    texts[7] = new String[]{"+3 Crit Damage", "+5 Alchemy Wisdom", "+150 SkyBlock XP", "Sting, The Primordial, Shriveled Cornea"};
                    texts[8] = new String[]{"+3 Crit Damage", "+150 SkyBlock XP", "Tarantula Minion XII Upgrade Stone"};
                }
                case WOLF -> {
                    table[0] = stats(Stats.SPEED, 1);
                    table[1] = stats(Stats.HEALTH, 2);
                    table[2] = stats(Stats.SPEED, 1);
                    table[3] = stats(Stats.HEALTH, 2);
                    table[4] = stats(Stats.CRITICAL_DAMAGE, 1);
                    table[5] = stats(Stats.HEALTH, 3);
                    table[6] = stats(Stats.CRITICAL_DAMAGE, 2);
                    table[7] = stats(Stats.SPEED, 1);
                    table[8] = stats(Stats.HEALTH, 5);
                    texts[0] = new String[]{"+1 Speed", "+15 SkyBlock XP", "+1 Magic Find on Sven Packmaster", "Red Claw Talisman recipe"};
                    texts[1] = new String[]{"+2 Health", "+25 SkyBlock XP", "+1 Magic Find on Sven Packmaster", "Radiant Power Orb, Golden Tooth, Edible Mace"};
                    texts[2] = new String[]{"+1 Speed", "+35 SkyBlock XP", "+1 Magic Find on Sven Packmaster", "Armor of the Pack recipe"};
                    texts[3] = new String[]{"+2 Health", "+50 SkyBlock XP", "+1 Magic Find on Sven Packmaster", "Red Claw Ring, Shaman Sword, Mana Flux Power Orb, Sven Minion"};
                    texts[4] = new String[]{"+1 Crit Damage", "+75 SkyBlock XP", "+1 Magic Find on Sven Packmaster", "Weird Tuba, Red Claw Artifact, Mastiff Armor"};
                    texts[5] = new String[]{"+3 Health", "+100 SkyBlock XP", "+1 Magic Find on Sven Packmaster", "Ethologist Talisman, Overflux Power Orb, Pooch Sword"};
                    texts[6] = new String[]{"+2 Crit Damage", "+125 SkyBlock XP", "+1 Magic Find on Sven Packmaster", "Ethologist Ring, Blood Injector, Wolfhound Armor"};
                    texts[7] = new String[]{"+1 Speed", "+150 SkyBlock XP", "+1 Magic Find on Sven Packmaster", "Ethologist Artifact, Plasmaflux Power Orb, Vengeful Monarch Necklace"};
                    texts[8] = new String[]{"+5 Health", "+150 SkyBlock XP", "+2 Magic Find on Sven Packmaster", "Sven Minion XII Upgrade Stone"};
                }
            }
            LEVEL_STATS.put(type, table);
            LEVEL_REWARDS_TEXT.put(type, texts);
        }
    }

    private static Map<Stats, Double> stats(Object... pairs) {
        Map<Stats, Double> map = new EnumMap<>(Stats.class);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put((Stats) pairs[i], ((Number) pairs[i + 1]).doubleValue());
        }
        return map;
    }

    // ------------------------------------------------------------------
    // Boss tier data
    // ------------------------------------------------------------------

    private static SlayerTier[] zombieTiers() {
        return new SlayerTier[]{
                SlayerTier.single(1, 7, 2_000, 100, 500, 15, 0, 5, "Revenant Horror",
                        "Life Drain"),
                SlayerTier.single(2, 44, 7_500, 1_000, 20_000, 25, 0, 25, "Revenant Horror",
                        "Life Drain", "Pestilence"),
                SlayerTier.single(3, 137, 20_000, 2_500, 400_000, 120, 0, 100, "Revenant Horror",
                        "Life Drain", "Pestilence", "Enrage"),
                SlayerTier.single(4, 217, 50_000, 5_000, 1_500_000, 400, 0, 500, "Revenant Horror",
                        "Life Drain", "Pestilence", "Enrage"),
                SlayerTier.single(5, 377, 100_000, 10_000, 10_000_000, 2_400, 0, 1_500, "Atoned Horror",
                        "Redemption", "Explosive Assault", "Thermonuclear")
        };
    }

    private static SlayerTier[] spiderTiers() {
        return new SlayerTier[]{
                SlayerTier.single(1, 26, 2_000, 250, 2_500, 40, 0, 5, "Tarantula Broodfather",
                        "Backstab"),
                SlayerTier.single(2, 79, 7_500, 650, 50_000, 80, 0, 25, "Tarantula Broodfather",
                        "Backstab", "Noxious Paralysis"),
                SlayerTier.single(3, 193, 20_000, 1_500, 1_000_000, 300, 0, 100, "Tarantula Broodfather",
                        "Backstab", "Noxious Paralysis", "Web of Lies"),
                SlayerTier.single(4, 251, 50_000, 3_000, 2_500_000, 600, 0, 500, "Tarantula Broodfather",
                        "Backstab", "Noxious Paralysis", "Web of Lies", "Bat Barrage"),
                new SlayerTier(5, 372, 100_000, 10_000, 10_000_000, 2_200, 0, 0, "Tarantula Broodfather",
                        "Conjoined Brood", 446, 20_000_000, 4_400, 0, new String[]{
                        "Backstab", "Noxious Paralysis", "Web of Lies", "Bat Barrage", "Till Death Do Us Part"
                })
        };
    }

    private static SlayerTier[] wolfTiers() {
        return new SlayerTier[]{
                SlayerTier.single(1, 38, 2_000, 750, 10_000, 200, 0, 5, "Sven Packmaster",
                        "Maul", "Bloodfrenzy", "Ferocious Charge", "Call the Alpha Pups"),
                SlayerTier.single(2, 88, 7_500, 2_000, 500_000, 400, 10, 25, "Sven Packmaster",
                        "Maul", "Bloodfrenzy", "Ferocious Charge", "Call the Alpha Pups"),
                SlayerTier.single(3, 184, 20_000, 5_000, 2_500_000, 600, 50, 100, "Sven Packmaster",
                        "Maul", "Bloodfrenzy", "Ferocious Charge", "Call the Alpha Pups", "Howl"),
                SlayerTier.single(4, 258, 50_000, 10_000, 10_000_000, 800, 200, 500, "Sven Packmaster",
                        "Maul", "Bloodfrenzy", "Ferocious Charge", "Call the Alpha Pups", "Howl"),
                SlayerTier.single(5, 512, 100_000, 20_000, 60_000_000, 1_500, 400, 1_500, "Packmaster Soul",
                        "Maul", "The Alpha Council", "Spectrerush", "Dematerialization", "Polterage")
        };
    }

    // ------------------------------------------------------------------
    // Drop tables (each drop rolls independently; tiers indexed 0..4)
    // ------------------------------------------------------------------

    private static int[] a(int... values) { return values; }
    private static double[] d(double... values) { return values; }

    private static SlayerDrop guaranteed(String id, String name, Material mat, Rarity rarity, int[] min, int[] max) {
        double[] chance = new double[5];
        for (int i = 0; i < 5; i++) chance[i] = 100.0;
        int minTier = 1;
        for (int i = 0; i < 5; i++) {
            if (i < min.length && (min[i] > 0 || max[i] > 0)) { minTier = i + 1; break; }
        }
        return new SlayerDrop(id, name, mat, rarity, minTier, min, max, chance, 0, false);
    }

    private static SlayerDrop chance(String id, String name, Material mat, Rarity rarity, int reqLevel,
                                      int[] min, int[] max, double[] chance, boolean dye) {
        int minTier = 5;
        for (int i = 0; i < 5; i++) {
            if (i < max.length && max[i] > 0) { minTier = i + 1; break; }
        }
        return new SlayerDrop(id, name, mat, rarity, minTier, min, max, chance, reqLevel, dye);
    }

    private static List<SlayerDrop> zombieDrops() {
        List<SlayerDrop> list = new ArrayList<>();
        list.add(guaranteed("REVENANT_FLESH", "Revenant Flesh", Material.ROTTEN_FLESH, Rarity.UNCOMMON,
                a(1, 4, 8, 16, 32), a(2, 8, 16, 32, 64)));
        list.add(chance("FOUL_FLESH", "Foul Flesh", Material.COAL, Rarity.RARE, 0,
                a(0, 1, 1, 2, 3), a(0, 1, 1, 2, 3), d(0, 10, 10, 10, 10), false));
        list.add(chance("UNDEAD_CATALYST", "Undead Catalyst", Material.PAPER, Rarity.RARE, 3,
                a(0, 1, 1, 1, 1), a(0, 1, 1, 1, 1), d(0, 1, 1, 1, 1), false));
        list.add(chance("REVENANT_CATALYST", "Revenant Catalyst", Material.PAPER, Rarity.EPIC, 6,
                a(0, 1, 1, 1, 1), a(0, 1, 1, 1, 1), d(0, 0.5, 0.5, 0.5, 0.5), false));
        list.add(chance("RUNE_PESTILENCE", "Pestilence Rune I", Material.PAPER, Rarity.UNCOMMON, 2,
                a(0, 1, 1, 1, 1), a(0, 1, 1, 1, 1), d(0, 0.25, 0.25, 0.25, 0.25), false));
        list.add(chance("REVENANT_SHARD", "Revenant Shard", Material.PRISMARINE_SHARD, Rarity.RARE, 3,
                a(0, 0, 1, 1, 1), a(0, 0, 1, 1, 1), d(0, 0, 1, 1, 1), false));
        list.add(chance("ENCHANTMENT_SMITE_6", "Enchanted Book (Smite VI)", Material.ENCHANTED_BOOK, Rarity.UNCOMMON, 4,
                a(0, 0, 1, 1, 1), a(0, 0, 1, 1, 1), d(0, 0, 0.25, 0.25, 0.25), false));
        list.add(chance("BEHEADED_HORROR", "Beheaded Horror", Material.PLAYER_HEAD, Rarity.EPIC, 5,
                a(0, 0, 1, 1, 1), a(0, 0, 1, 1, 1), d(0, 0, 0.1, 0.1, 0.1), false));
        list.add(chance("PARAGON_SHARD", "Paragon Shard", Material.PRISMARINE_SHARD, Rarity.RARE, 5,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.1, 0.2), false));
        list.add(chance("RUNE_SNAKE", "Snake Rune I", Material.PAPER, Rarity.RARE, 6,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.15, 0.15), false));
        list.add(chance("FESTERING_MAGGOT", "Festering Maggot", Material.MAGMA_CREAM, Rarity.RARE, 6,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.1, 0.1), false));
        list.add(chance("SCYTHE_BLADE", "Scythe Blade", Material.DIAMOND, Rarity.LEGENDARY, 7,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.1, 0.2), false));
        list.add(chance("REVENANT_VISCERA", "Revenant Viscera", Material.ROTTEN_FLESH, Rarity.RARE, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 10), false));
        list.add(chance("SHARD_OF_THE_SHREDDED", "Shredded Sinew", Material.PAPER, Rarity.RARE, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 0.1), false));
        list.add(chance("SEVERED_HAND", "Severed Hand", Material.ROTTEN_FLESH, Rarity.EPIC, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 0.075), false));
        list.add(chance("WARDEN_HEART", "Warden Heart", Material.ROTTEN_FLESH, Rarity.MYTHIC, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 0.02), false));
        list.add(chance("MATCHA_DYE", "Matcha Dye", Material.LIME_DYE, Rarity.EPIC, 0,
                a(1, 1, 1, 1, 1), a(1, 1, 1, 1, 1),
                d(0.00004, 0.0001, 0.0002, 0.0004, 0.001), true));
        return List.copyOf(list);
    }

    private static List<SlayerDrop> spiderDrops() {
        List<SlayerDrop> list = new ArrayList<>();
        list.add(guaranteed("TARANTULA_WEB", "Tarantula Web", Material.STRING, Rarity.UNCOMMON,
                a(1, 4, 8, 16, 32), a(2, 8, 16, 32, 64)));
        list.add(chance("TOXIC_ARROW_POISON", "Toxic Arrow Poison", Material.SPIDER_EYE, Rarity.UNCOMMON, 1,
                a(0, 8, 16, 32, 64), a(0, 8, 16, 32, 64), d(0, 5, 5, 5, 5), false));
        list.add(chance("SPIDER_CATALYST", "Spider Catalyst", Material.PAPER, Rarity.RARE, 2,
                a(0, 1, 1, 1, 1), a(0, 1, 1, 1, 1), d(0, 1, 1, 1, 1), false));
        list.add(chance("RUNE_BITE", "Bite Rune I", Material.PAPER, Rarity.UNCOMMON, 3,
                a(0, 1, 1, 1, 1), a(0, 1, 1, 1, 1), d(0, 0.25, 0.25, 0.25, 0.25), false));
        list.add(chance("TARANTULA_CATALYST", "Tarantula Catalyst", Material.PAPER, Rarity.EPIC, 4,
                a(0, 0, 1, 1, 1), a(0, 0, 1, 1, 1), d(0, 0, 0.5, 0.5, 0.5), false));
        list.add(chance("ENCHANTMENT_BANE_OF_ARTHROPODS_6", "Enchanted Book (Bane of Arthropods VI)", Material.ENCHANTED_BOOK, Rarity.UNCOMMON, 4,
                a(0, 0, 1, 1, 1), a(0, 0, 1, 1, 1), d(0, 0, 0.25, 0.25, 0.25), false));
        list.add(chance("FLY_SWATTER", "Fly Swatter", Material.PAPER, Rarity.RARE, 5,
                a(0, 0, 1, 1, 1), a(0, 0, 1, 1, 1), d(0, 0, 0.25, 0.25, 0.25), false));
        list.add(chance("TARANTULA_TALISMAN", "Tarantula Talisman", Material.PLAYER_HEAD, Rarity.RARE, 6,
                a(0, 0, 1, 1, 1), a(0, 0, 1, 1, 1), d(0, 0, 0.25, 0.25, 0.25), false));
        list.add(chance("PARAGON_SHARD", "Paragon Shard", Material.PRISMARINE_SHARD, Rarity.RARE, 5,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.1, 0.2), false));
        list.add(chance("RUNE_DARKNESS_WITHIN", "Darkness Within Rune I", Material.PAPER, Rarity.RARE, 6,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.25, 0.25), false));
        list.add(chance("VIAL_OF_VENOM", "Vial of Venom", Material.PLAYER_HEAD, Rarity.EPIC, 6,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.1, 0.1), false));
        list.add(chance("DIGESTED_MOSQUITO", "Digested Mosquito", Material.ROTTEN_FLESH, Rarity.LEGENDARY, 7,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.1, 0.1), false));
        list.add(chance("PRIMORDIAL_SHARD", "Primordial Shard", Material.PRISMARINE_SHARD, Rarity.RARE, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 1), false));
        list.add(chance("SHRIVELED_WASP", "Shriveled Wasp", Material.SPIDER_EYE, Rarity.RARE, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 0.2), false));
        list.add(chance("ENSNARED_SNAIL", "Ensnared Snail", Material.PAPER, Rarity.EPIC, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 0.075), false));
        list.add(chance("PRIMORDIAL_EYE", "Primordial Eye", Material.PLAYER_HEAD, Rarity.LEGENDARY, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 0.02), false));
        list.add(chance("TARANTULA_SILK", "Tarantula Silk", Material.PAPER, Rarity.RARE, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 5), false));
        list.add(chance("BRICK_RED_DYE", "Brick Red Dye", Material.RED_DYE, Rarity.EPIC, 0,
                a(1, 1, 1, 1, 1), a(1, 1, 1, 1, 1),
                d(0.00004, 0.0001, 0.0002, 0.0004, 0.001), true));
        return List.copyOf(list);
    }

    private static List<SlayerDrop> wolfDrops() {
        List<SlayerDrop> list = new ArrayList<>();
        list.add(guaranteed("WOLF_TOOTH", "Wolf Tooth", Material.GHAST_TEAR, Rarity.UNCOMMON,
                a(1, 4, 8, 16, 32), a(2, 8, 16, 32, 64)));
        list.add(chance("HAMSTER_WHEEL", "Hamster Wheel", Material.OAK_TRAPDOOR, Rarity.RARE, 2,
                a(0, 1, 2, 3, 4), a(0, 1, 2, 3, 4), d(0, 5, 5, 5, 5), false));
        list.add(chance("RUNE_SPIRIT", "Spirit Rune I", Material.PAPER, Rarity.UNCOMMON, 2,
                a(0, 1, 1, 1, 1), a(0, 1, 1, 1, 1), d(0, 0.25, 0.25, 0.25, 0.25), false));
        list.add(chance("FURBALL", "Furball", Material.PAPER, Rarity.RARE, 3,
                a(0, 0, 1, 1, 1), a(0, 0, 1, 1, 1), d(0, 0, 1, 1, 1), false));
        list.add(chance("ENCHANTMENT_CRITICAL_6", "Enchanted Book (Critical VI)", Material.ENCHANTED_BOOK, Rarity.UNCOMMON, 4,
                a(0, 0, 1, 1, 1), a(0, 0, 1, 1, 1), d(0, 0, 0.25, 0.25, 0.25), false));
        list.add(chance("ENCHANTMENT_BUTCHER_6", "Enchanted Book (Butcher VI)", Material.ENCHANTED_BOOK, Rarity.UNCOMMON, 4,
                a(0, 0, 1, 1, 1), a(0, 0, 1, 1, 1), d(0, 0, 0.25, 0.25, 0.25), false));
        list.add(chance("RED_CLAW_EGG", "Red Claw Egg", Material.PAPER, Rarity.RARE, 5,
                a(0, 0, 1, 1, 1), a(0, 0, 1, 1, 1), d(0, 0, 0.2, 0.2, 0.2), false));
        list.add(chance("SLAYENT_RING", "Slayen't Ring", Material.PAPER, Rarity.RARE, 6,
                a(0, 0, 1, 1, 1), a(0, 0, 1, 1, 1), d(0, 0, 0.15, 0.15, 0.15), false));
        list.add(chance("PARAGON_SHARD", "Paragon Shard", Material.PRISMARINE_SHARD, Rarity.RARE, 5,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.1, 0.2), false));
        list.add(chance("RUNE_COUTURE", "Couture Rune I", Material.PAPER, Rarity.RARE, 6,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.15, 0.15), false));
        list.add(chance("OVERFLUX_CAPACITOR", "Overflux Capacitor", Material.QUARTZ, Rarity.EPIC, 6,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.1, 0.1), false));
        list.add(chance("BOWL_OF_FRESH_AIR", "Bowl of Fresh Air", Material.BOWL, Rarity.RARE, 6,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.1, 0.1), false));
        list.add(chance("GRIZZLY_BAIT", "Grizzly Salmon", Material.COD, Rarity.RARE, 7,
                a(0, 0, 0, 1, 1), a(0, 0, 0, 1, 1), d(0, 0, 0, 0.1, 0.1), false));
        list.add(chance("GOLDEN_TOOTH", "Golden Tooth", Material.GOLD_NUGGET, Rarity.RARE, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 10), false));
        list.add(chance("PACKMASTER_SHARD", "Packmaster Shard", Material.PRISMARINE_SHARD, Rarity.RARE, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 1), false));
        list.add(chance("EVER_REGENERATING_HEART", "Ever Regenerating Heart", Material.MAGMA_CREAM, Rarity.EPIC, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 0.15), false));
        list.add(chance("NATURE_SPIRIT", "Nature Spirit", Material.PAPER, Rarity.RARE, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 0.075), false));
        list.add(chance("POINTY_EYE", "Pointy Eye", Material.SPIDER_EYE, Rarity.RARE, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 0.075), false));
        list.add(chance("SOUL_OF_THE_OMEGA", "Soul of the Omega", Material.PAPER, Rarity.LEGENDARY, 7,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 0.03), false));
        list.add(chance("PLASMA_NUCLEUS", "Plasma Nucleus", Material.INK_SAC, Rarity.LEGENDARY, 8,
                a(0, 0, 0, 0, 1), a(0, 0, 0, 0, 1), d(0, 0, 0, 0, 0.02), false));
        list.add(chance("CELESTE_DYE", "Celeste Dye", Material.LIGHT_BLUE_DYE, Rarity.EPIC, 0,
                a(1, 1, 1, 1, 1), a(1, 1, 1, 1, 1),
                d(0.00004, 0.0001, 0.0002, 0.0004, 0.001), true));
        return List.copyOf(list);
    }
}
