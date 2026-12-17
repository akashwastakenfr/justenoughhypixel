package fun.ascent.skyblock.entity.mob.dungeon;

import fun.ascent.skyblock.entity.loot.DropTable;
import fun.ascent.skyblock.entity.loot.MobDrop;
import fun.ascent.skyblock.entity.mob.MobCategory;
import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.entity.mob.ai.LastAttackerTarget;
import fun.ascent.skyblock.entity.mob.ai.MeleeChaseGoal;
import fun.ascent.skyblock.entity.mob.ai.NearestPlayerTarget;
import fun.ascent.skyblock.item.ItemRegistry;
import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.player.stats.Stats;
import lombok.NonNull;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.entity.ai.GoalSelector;
import net.minestom.server.entity.ai.TargetSelector;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Configurable Catacombs mob / boss. Stats are scaled per floor by the
 * dungeon spawner; a single class keeps entity behaviour consistent.
 */
public class DungeonMob extends SkyblockMobEntity {

    private static final double GEAR_DROP_CHANCE = 2.5;

    private static final String UNDEAD_ESSENCE = "UNDEAD_ESSENCE";
    private static final String WITHER_ESSENCE = "WITHER_ESSENCE";
    private static final String SPIDER_ESSENCE = "SPIDER_ESSENCE";
    private static final String ICE_ESSENCE = "ICE_ESSENCE";
    private static final String DIAMOND_ESSENCE = "DIAMOND_ESSENCE";
    private static final String GOLD_ESSENCE = "GOLD_ESSENCE";
    private static final String DRACONIC_ESSENCE = "DRACONIC_ESSENCE";

    private static final Map<String, EssenceSpec> ESSENCES = Map.ofEntries(
            Map.entry(UNDEAD_ESSENCE, new EssenceSpec("Undead Essence", Rarity.RARE)),
            Map.entry(WITHER_ESSENCE, new EssenceSpec("Wither Essence", Rarity.EPIC)),
            Map.entry(SPIDER_ESSENCE, new EssenceSpec("Spider Essence", Rarity.RARE)),
            Map.entry(ICE_ESSENCE, new EssenceSpec("Ice Essence", Rarity.RARE)),
            Map.entry(DIAMOND_ESSENCE, new EssenceSpec("Diamond Essence", Rarity.RARE)),
            Map.entry(GOLD_ESSENCE, new EssenceSpec("Gold Essence", Rarity.RARE)),
            Map.entry(DRACONIC_ESSENCE, new EssenceSpec("Draconic Essence", Rarity.EPIC))
    );

    private static final Map<String, String> DISPLAY_NAME_OVERRIDES = Map.ofEntries(
            Map.entry("CRYPT_DREADLORD_SWORD", "Dreadlord Sword"),
            Map.entry("CONJURING_SWORD", "Conjuring"),
            Map.entry("BAT_WAND", "Spirit Sceptre"),
            Map.entry("LAST_BREATH", "Last Breath"),
            Map.entry("LIVID_DAGGER", "Livid Dagger"),
            Map.entry("SHADOW_FURY", "Shadow Fury"),
            Map.entry("GIANTS_SWORD", "Giant's Sword"),
            Map.entry("DARK_CLAYMORE", "Dark Claymore"),
            Map.entry("BONZO_STAFF", "Bonzo's Staff"),
            Map.entry("BONZO_FRAGMENT", "Bonzo Fragment"),
            Map.entry("BONZO_MASK", "Bonzo Mask"),
            Map.entry("SCARF_FRAGMENT", "Scarf Fragment"),
            Map.entry("SCARF_STUDIES", "Scarf's Studies"),
            Map.entry("SCARF_GRIMOIRE", "Scarf's Grimoire"),
            Map.entry("THORN_FRAGMENT", "Thorn Fragment"),
            Map.entry("LIVID_FRAGMENT", "Livid Fragment"),
            Map.entry("MIMIC_FRAGMENT", "Mimic Fragment"),
            Map.entry("SPIRIT_WING", "Spirit Wing"),
            Map.entry("SPIRIT_BONE", "Spirit Bone"),
            Map.entry("SPIRIT_MASK", "Spirit Mask"),
            Map.entry("SPIRIT_SWORD", "Spirit Sword"),
            Map.entry("FEL_PEARL", "Fel Pearl"),
            Map.entry("PREMIUM_FLESH", "Premium Flesh"),
            Map.entry("MIDAS_JEWEL", "Midas Jewel"),
            Map.entry("DIAMOND_ATOM", "Diamond Atom"),
            Map.entry("EARTH_SHARD", "Earthen Blade"),
            Map.entry("WATCHER_EYE", "Watcher Eye"),
            Map.entry("NECRON_HANDLE", "Necron's Handle"),
            Map.entry("SADAN_BROOCH", "Sadan's Brooch"),
            Map.entry("ICE_SPRAY_WAND", "Ice Spray Wand"),
            Map.entry("SUPERIOR_FRAGMENT", "Superior Dragon Fragment"),
            Map.entry("STRONG_FRAGMENT", "Strong Dragon Fragment"),
            Map.entry("YOUNG_FRAGMENT", "Young Dragon Fragment"),
            Map.entry("OLD_FRAGMENT", "Old Dragon Fragment"),
            Map.entry("WISE_FRAGMENT", "Wise Dragon Fragment"),
            Map.entry("UNSTABLE_FRAGMENT", "Unstable Dragon Fragment"),
            Map.entry("HOLY_FRAGMENT", "Holy Dragon Fragment"),
            Map.entry("SKELETON_LORD_BOW", "Skeleton Lord Bow")
    );

    private final String mobName;
    private final int mobLevel;
    private final float health;
    private final float damage;
    private final float speed;
    private final double combatXp;
    private final double coins;
    private final int orbXp;
    private final MobCategory category;
    private final boolean boss;
    private final Runnable onKill;
    private boolean killCallbackFired;
    private boolean shielded;

    public DungeonMob(EntityType type, String name, int level, double health, double damage, double speed,
                      double combatXp, double coins, int orbXp, MobCategory category,
                      boolean boss, @Nullable Runnable onKill) {
        super(type, true);
        this.mobName = name;
        this.mobLevel = level;
        this.health = (float) health;
        this.damage = (float) damage;
        this.speed = (float) speed;
        this.combatXp = combatXp;
        this.coins = coins;
        this.orbXp = orbXp;
        this.category = category;
        this.boss = boss;
        this.onKill = onKill;
        finishSetup();
        applyEquipment(type, boss);
    }

    private void applyEquipment(EntityType type, boolean boss) {
        if (type == EntityType.ZOMBIE || type == EntityType.ZOMBIE_VILLAGER || type == EntityType.HUSK) {
            setEquipment(EquipmentSlot.HELMET, ItemStack.of(boss ? Material.NETHERITE_HELMET : Material.IRON_HELMET));
            setEquipment(EquipmentSlot.CHESTPLATE, ItemStack.of(boss ? Material.NETHERITE_CHESTPLATE : Material.CHAINMAIL_CHESTPLATE));
            setEquipment(EquipmentSlot.LEGGINGS, ItemStack.of(boss ? Material.NETHERITE_LEGGINGS : Material.CHAINMAIL_LEGGINGS));
            setEquipment(EquipmentSlot.BOOTS, ItemStack.of(boss ? Material.NETHERITE_BOOTS : Material.CHAINMAIL_BOOTS));
            setEquipment(EquipmentSlot.MAIN_HAND, ItemStack.of(boss ? Material.NETHERITE_SWORD : Material.IRON_SWORD));
        } else if (type == EntityType.SKELETON || type == EntityType.STRAY) {
            setEquipment(EquipmentSlot.HELMET, ItemStack.of(Material.CHAINMAIL_HELMET));
            setEquipment(EquipmentSlot.CHESTPLATE, ItemStack.of(Material.CHAINMAIL_CHESTPLATE));
            setEquipment(EquipmentSlot.MAIN_HAND, ItemStack.of(Material.BOW));
        } else if (type == EntityType.WITHER_SKELETON) {
            setEquipment(EquipmentSlot.MAIN_HAND, ItemStack.of(boss ? Material.NETHERITE_SWORD : Material.STONE_SWORD));
        } else if (type == EntityType.DROWNED) {
            setEquipment(EquipmentSlot.MAIN_HAND, ItemStack.of(Material.TRIDENT));
        }
    }

    public void setShielded(boolean shielded) {
        this.shielded = shielded;
    }

    public boolean isShielded() {
        return shielded;
    }

    @Override
    public boolean damage(@NotNull net.minestom.server.entity.damage.Damage source) {
        if (shielded) return false;
        return super.damage(source);
    }

    @Override
    public void kill() {
        boolean wasAlive = !isDead() && !isRemoved();
        super.kill();
        if (wasAlive && !killCallbackFired) {
            killCallbackFired = true;
            if (onKill != null) {
                try {
                    onKill.run();
                } catch (Exception e) {
                    System.err.println("[Dungeon] Mob kill callback failed: " + e.getMessage());
                }
            }
        }
    }

    @Override
    public String displayName() {
        return mobName;
    }

    @Override
    public int level() {
        return mobLevel;
    }

    @Override
    public float baseStat(Stats stat) {
        return switch (stat) {
            case HEALTH -> health;
            case DAMAGE -> damage;
            case SPEED -> speed;
            default -> 0f;
        };
    }

    @Override
    public @NonNull List<MobCategory> categories() {
        return List.of(category);
    }

    @Override
    public @NotNull List<GoalSelector> buildGoals() {
        return List.of(new MeleeChaseGoal(this, 2.4, 20));
    }

    @Override
    public @NotNull List<TargetSelector> buildTargets() {
        return List.of(
                new LastAttackerTarget(this, 40),
                new NearestPlayerTarget(this, boss ? 24 : 14)
        );
    }

    @Override
    public long attackCooldown() {
        return boss ? 700L : 500L;
    }

    @Override
    public double combatXpReward() {
        return combatXp;
    }

    @Override
    public double coinsReward() {
        return coins;
    }

    @Override
    public int xpOrbReward() {
        return orbXp;
    }

    @Override
    public @Nullable DropTable dropTable() {
        return new DropTable() {
            @Override
            public List<MobDrop> drops() {
                return buildDrops();
            }
        };
    }

    // ------------------------------------------------------------------
    // Catacombs loot table (official-style essence + 2.5% gear drops)
    // ------------------------------------------------------------------

    private List<MobDrop> buildDrops() {
        List<MobDrop> drops = new ArrayList<>();
        String name = cleanMobName(mobName);
        String key = name.toLowerCase(Locale.ROOT);
        if (boss) {
            addBossDrops(drops, key);
        } else if (!addNamedMobDrops(drops, key)) {
            addFallbackDrops(drops, key);
        }
        if (drops.isEmpty()) {
            addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
        }
        return drops;
    }

    private int floorTier() {
        if (mobLevel >= 200) return 7;
        if (mobLevel >= 150) return 6;
        if (mobLevel >= 100) return 5;
        if (mobLevel >= 70) return 4;
        if (mobLevel >= 45) return 3;
        if (mobLevel >= 25) return 2;
        if (mobLevel >= 12) return 1;
        return 0;
    }

    private boolean addNamedMobDrops(List<MobDrop> drops, String key) {
        switch (key) {
            case "zombie grunt" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addArmorSet(drops, "ROTTEN", GEAR_DROP_CHANCE);
                addVanillaDrop(drops, Material.ROTTEN_FLESH, 15.0, 1, 2);
            }
            case "zombie soldier" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addArmorSet(drops, "ZOMBIE_SOLDIER", GEAR_DROP_CHANCE);
                addGearDrop(drops, "ZOMBIE_SOLDIER_CUTLASS", GEAR_DROP_CHANCE);
            }
            case "zombie knight" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addArmorSet(drops, "ZOMBIE_KNIGHT", GEAR_DROP_CHANCE);
                addGearDrop(drops, "ZOMBIE_KNIGHT_SWORD", GEAR_DROP_CHANCE);
            }
            case "zombie commander" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addArmorSet(drops, "ZOMBIE_COMMANDER", GEAR_DROP_CHANCE);
                addGearDrop(drops, "ZOMBIE_COMMANDER_WHIP", GEAR_DROP_CHANCE);
            }
            case "zombie lord" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 2, 3);
                addArmorSet(drops, "ZOMBIE_LORD", GEAR_DROP_CHANCE);
            }
            case "skeleton grunt" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addArmorSet(drops, "SKELETON_GRUNT", GEAR_DROP_CHANCE);
                addVanillaDrop(drops, Material.BONE, 15.0, 1, 1);
            }
            case "skeleton soldier" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addArmorSet(drops, "SKELETON_SOLDIER", GEAR_DROP_CHANCE);
            }
            case "skeleton master" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addArmorSet(drops, "SKELETON_MASTER", GEAR_DROP_CHANCE);
            }
            case "skeleton lord" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 2, 3);
                addArmorSet(drops, "SKELETON_LORD", GEAR_DROP_CHANCE);
                addGearDrop(drops, "SKELETON_LORD_BOW", GEAR_DROP_CHANCE);
            }
            case "scared skeleton" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 1);
                addGearDrop(drops, "MACHINE_GUN_BOW", GEAR_DROP_CHANCE);
                addVanillaDrop(drops, Material.BONE, 15.0, 1, 1);
            }
            case "undead skeleton" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 1);
                addVanillaDrop(drops, Material.BONE, 20.0, 1, 1);
                addVanillaDrop(drops, Material.ARROW, 10.0, 1, 2);
            }
            case "sniper" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 1);
                addGearDrop(drops, "SNIPER_HELMET", GEAR_DROP_CHANCE);
                addGearDrop(drops, "SNIPER_BOW", GEAR_DROP_CHANCE);
                addVanillaDrop(drops, Material.ARROW, 15.0, 1, 2);
            }
            case "super archer" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addArmorSet(drops, "BOUNCY", GEAR_DROP_CHANCE);
                addVanillaDrop(drops, Material.ARROW, 20.0, 1, 3);
            }
            case "skeletor", "skeletor prime" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addArmorSet(drops, "SKELETOR", GEAR_DROP_CHANCE);
                addVanillaDrop(drops, Material.BONE, 15.0, 1, 2);
            }
            case "tank zombie" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addArmorSet(drops, "HEAVY", GEAR_DROP_CHANCE);
                addVanillaDrop(drops, Material.ROTTEN_FLESH, 15.0, 1, 2);
            }
            case "super tank zombie" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addArmorSet(drops, "SUPER_HEAVY", GEAR_DROP_CHANCE);
                addGearDrop(drops, "EARTH_SHARD", GEAR_DROP_CHANCE);
            }
            case "crypt undead" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 1);
                addArmorSet(drops, "ROTTEN", 1.0);
                addVanillaDrop(drops, Material.ROTTEN_FLESH, 20.0, 1, 2);
            }
            case "crypt lurker" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 1);
                addGearDrop(drops, "PREMIUM_FLESH", 0.1);
                addVanillaDrop(drops, Material.ROTTEN_FLESH, 15.0, 1, 1);
            }
            case "crypt souleater" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 1);
                addVanillaDrop(drops, Material.ROTTEN_FLESH, 15.0, 1, 2);
            }
            case "crypt dreadlord" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addGearDrop(drops, "CRYPT_DREADLORD_SWORD", GEAR_DROP_CHANCE);
                addVanillaDrop(drops, Material.COAL, 10.0, 1, 1);
            }
            case "withermancer" -> {
                addEssenceDrop(drops, WITHER_ESSENCE, 10.0, 1, 2);
                addGearDrop(drops, "CONJURING_SWORD", GEAR_DROP_CHANCE);
                addVanillaDrop(drops, Material.COAL, 10.0, 1, 1);
            }
            case "fel", "fels" -> {
                addEssenceDrop(drops, WITHER_ESSENCE, 10.0, 1, 2);
                addGearDrop(drops, "FEL_PEARL", 5.0);
            }
            case "cellar spider", "lonely spider" -> {
                addEssenceDrop(drops, SPIDER_ESSENCE, 10.0, 1, 2);
                addVanillaDrop(drops, Material.STRING, 25.0, 1, 2);
            }
            case "shadow assassin" -> {
                for (int i = 0; i < 8; i++) {
                    addEssenceDrop(drops, WITHER_ESSENCE, 10.0, 1, 2);
                }
                addGearDrop(drops, "SILENT_DEATH", GEAR_DROP_CHANCE);
                addGearDrop(drops, "SHADOW_ASSASSIN_CLOAK", GEAR_DROP_CHANCE);
            }
            case "frozen adventurer" -> {
                addEssenceDrop(drops, ICE_ESSENCE, 10.0, 1, 2);
                addGearDrop(drops, "ICE_SPRAY_WAND", 0.5);
            }
            case "lost adventurer" -> {
                addEssenceDrop(drops, DRACONIC_ESSENCE, 10.0, 1, 2);
                addGearDrop(drops, "SUPERIOR_FRAGMENT", 0.5);
                addGearDrop(drops, "STRONG_FRAGMENT", 0.5);
                addGearDrop(drops, "YOUNG_FRAGMENT", 0.5);
                addGearDrop(drops, "OLD_FRAGMENT", 0.5);
                addGearDrop(drops, "WISE_FRAGMENT", 0.5);
                addGearDrop(drops, "UNSTABLE_FRAGMENT", 0.5);
                addGearDrop(drops, "HOLY_FRAGMENT", 0.5);
            }
            case "angry archaeologist" -> {
                addEssenceDrop(drops, DIAMOND_ESSENCE, 10.0, 1, 2);
                addGearDrop(drops, "DIAMOND_ATOM", 0.1);
            }
            case "king midas" -> {
                addEssenceDrop(drops, GOLD_ESSENCE, 10.0, 1, 2);
                addGearDrop(drops, "MIDAS_JEWEL", 1.0);
            }
            case "mimic" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addGearDrop(drops, "MIMIC_FRAGMENT", GEAR_DROP_CHANCE);
            }
            case "undead performer", "watcher undead", "rogue guardian" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
                addVanillaDrop(drops, Material.ROTTEN_FLESH, 15.0, 1, 2);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void addFallbackDrops(List<MobDrop> drops, String key) {
        if (key.contains("spider")) {
            addEssenceDrop(drops, SPIDER_ESSENCE, 10.0, 1, 2);
            addVanillaDrop(drops, Material.STRING, 20.0, 1, 2);
        } else if (key.contains("skeleton") || key.contains("skeletor") || key.contains("withermancer")) {
            addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 1);
            addVanillaDrop(drops, Material.BONE, 15.0, 1, 1);
        } else if (key.contains("zombie") || key.contains("undead") || key.contains("crypt")
                || key.contains("ghoul") || key.contains("guardian")) {
            addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 2);
            addVanillaDrop(drops, Material.ROTTEN_FLESH, 15.0, 1, 2);
        } else {
            addEssenceDrop(drops, UNDEAD_ESSENCE, 10.0, 1, 1);
        }
    }

    private void addBossDrops(List<MobDrop> drops, String key) {
        switch (key) {
            case "bonzo" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 100.0, 4, 8);
                addGearDrop(drops, "BONZO_FRAGMENT", 75.0);
                addGearDrop(drops, "BONZO_STAFF", 1.0);
                addGearDrop(drops, "BONZO_MASK", 0.5);
            }
            case "scarf" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 100.0, 6, 10);
                addGearDrop(drops, "SCARF_FRAGMENT", 75.0);
                addGearDrop(drops, "SCARF_STUDIES", 1.0);
                addGearDrop(drops, "SCARF_GRIMOIRE", 0.5);
            }
            case "the professor" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 100.0, 8, 12);
                addEssenceDrop(drops, WITHER_ESSENCE, 50.0, 1, 2);
                addArmorSet(drops, "ADAPTIVE", GEAR_DROP_CHANCE);
            }
            case "thorn" -> {
                addEssenceDrop(drops, WITHER_ESSENCE, 100.0, 4, 8);
                addGearDrop(drops, "THORN_FRAGMENT", 75.0);
                addGearDrop(drops, "SPIRIT_WING", 10.0);
                addGearDrop(drops, "SPIRIT_BONE", 10.0);
                addGearDrop(drops, "SPIRIT_SWORD", 1.0);
                addGearDrop(drops, "SPIRIT_MASK", 0.5);
            }
            case "livid" -> {
                addEssenceDrop(drops, WITHER_ESSENCE, 100.0, 4, 8);
                addGearDrop(drops, "LIVID_FRAGMENT", 75.0);
                addGearDrop(drops, "LAST_BREATH", 1.0);
                addGearDrop(drops, "LIVID_DAGGER", 1.0);
                addGearDrop(drops, "SHADOW_FURY", 0.5);
                addGearDrop(drops, "SHADOW_ASSASSIN_CLOAK", GEAR_DROP_CHANCE);
            }
            case "sadan" -> {
                addEssenceDrop(drops, WITHER_ESSENCE, 100.0, 8, 12);
                addGearDrop(drops, "SADAN_BROOCH", 1.0);
                addGearDrop(drops, "NECROMANCER_SWORD", 0.5);
                addGearDrop(drops, "GIANTS_SWORD", 0.5);
                addArmorSet(drops, "NECROMANCER_LORD", 1.0);
            }
            case "maxor", "storm", "goldor", "necron", "the wither king" -> {
                addEssenceDrop(drops, WITHER_ESSENCE, 100.0, 12, 20);
                addGearDrop(drops, "WITHER_BLOOD", 5.0);
                addGearDrop(drops, "WITHER_CATALYST", 5.0);
                addGearDrop(drops, "NECRON_HANDLE", 0.5);
                if (mobLevel >= 300) {
                    addGearDrop(drops, "DARK_CLAYMORE", 0.1);
                }
            }
            case "the watcher" -> {
                addEssenceDrop(drops, UNDEAD_ESSENCE, 100.0, 4, 8);
                addGearDrop(drops, "WATCHER_EYE", 1.0);
            }
            default -> {
                addEssenceDrop(drops, floorTier() >= 4 ? WITHER_ESSENCE : UNDEAD_ESSENCE, 100.0, 4, 8);
                addGearDrop(drops, "WATCHER_EYE", 1.0);
            }
        }
    }

    private static void addArmorSet(List<MobDrop> drops, String prefix, double chance) {
        addGearDrop(drops, prefix + "_HELMET", chance);
        addGearDrop(drops, prefix + "_CHESTPLATE", chance);
        addGearDrop(drops, prefix + "_LEGGINGS", chance);
        addGearDrop(drops, prefix + "_BOOTS", chance);
    }

    private static void addEssenceDrop(List<MobDrop> drops, String essenceId, double chance, int min, int max) {
        drops.add(new MobDrop(essenceStack(essenceId), chance, min, max));
    }

    private static void addGearDrop(List<MobDrop> drops, String itemId, double chance) {
        ItemStack stack = gearStack(itemId);
        if (stack != null) {
            drops.add(new MobDrop(stack, chance, 1, 1));
        }
    }

    private static void addVanillaDrop(List<MobDrop> drops, Material material, double chance, int min, int max) {
        ItemStack stack = null;
        try {
            SkyblockItem item = ItemRegistry.getItem(material.name());
            if (item != null) stack = item.buildItemStack();
        } catch (Exception ignored) {}
        if (stack == null) stack = ItemStack.of(material);
        drops.add(new MobDrop(stack, chance, min, max));
    }

    private static ItemStack essenceStack(String id) {
        try {
            SkyblockItem registered = ItemRegistry.getItem(id);
            if (registered != null) return registered.buildItemStack();
        } catch (Exception ignored) {}

        EssenceSpec spec = ESSENCES.getOrDefault(id, new EssenceSpec(fallbackDisplayName(id), Rarity.RARE));
        return SkyblockItem.builder(id, Material.PAPER, spec.rarity())
                .displayName(spec.name())
                .itemType(ItemType.NONE)
                .description("<dark_gray>Dungeon Essence", " ", "<gray>Used to upgrade dungeon items.")
                .build()
                .buildItemStack();
    }

    private static ItemStack gearStack(String id) {
        try {
            SkyblockItem registered = ItemRegistry.getItem(id);
            if (registered != null && registered.getMaterial() != Material.AIR) {
                return registered.buildItemStack();
            }
        } catch (Exception ignored) {}
        return fallbackGearStack(id);
    }

    private static ItemStack fallbackGearStack(String id) {
        Material material = fallbackMaterial(id);
        Rarity rarity = fallbackRarity(id);
        ItemType type = fallbackItemType(id);
        return SkyblockItem.builder(id, material, rarity)
                .displayName(fallbackDisplayName(id))
                .itemType(type)
                .build()
                .buildItemStack();
    }

    private static Material fallbackMaterial(String id) {
        if (id.endsWith("_HELMET")) return Material.LEATHER_HELMET;
        if (id.endsWith("_CHESTPLATE")) return Material.LEATHER_CHESTPLATE;
        if (id.endsWith("_LEGGINGS")) return Material.LEATHER_LEGGINGS;
        if (id.endsWith("_BOOTS")) return Material.LEATHER_BOOTS;
        return switch (id) {
            case "CRYPT_DREADLORD_SWORD", "SILENT_DEATH", "LIVID_DAGGER", "GIANTS_SWORD" -> Material.IRON_SWORD;
            case "CONJURING_SWORD", "DARK_CLAYMORE", "EARTH_SHARD" -> Material.STONE_SWORD;
            case "SHADOW_FURY" -> Material.DIAMOND_SWORD;
            case "LAST_BREATH", "MACHINE_GUN_BOW", "SNIPER_BOW", "SKELETON_LORD_BOW" -> Material.BOW;
            case "BONZO_STAFF" -> Material.BLAZE_ROD;
            case "ICE_SPRAY_WAND", "NECRON_HANDLE" -> Material.STICK;
            case "SPIRIT_MASK", "SNIPER_HELMET", "WATCHER_EYE" -> Material.PLAYER_HEAD;
            default -> Material.PAPER;
        };
    }

    private static ItemType fallbackItemType(String id) {
        if (id.endsWith("_HELMET")) return ItemType.HELMET;
        if (id.endsWith("_CHESTPLATE")) return ItemType.CHESTPLATE;
        if (id.endsWith("_LEGGINGS")) return ItemType.LEGGINGS;
        if (id.endsWith("_BOOTS")) return ItemType.BOOTS;
        return switch (id) {
            case "DARK_CLAYMORE", "GIANTS_SWORD" -> ItemType.LONGSWORD;
            case "LAST_BREATH", "MACHINE_GUN_BOW", "SNIPER_BOW", "SKELETON_LORD_BOW" -> ItemType.BOW;
            case "CRYPT_DREADLORD_SWORD", "CONJURING_SWORD", "SILENT_DEATH", "LIVID_DAGGER",
                 "SHADOW_FURY", "BONZO_STAFF", "EARTH_SHARD" -> ItemType.SWORD;
            case "ICE_SPRAY_WAND" -> ItemType.WAND;
            case "SHADOW_ASSASSIN_CLOAK" -> ItemType.CLOAK;
            default -> ItemType.NONE;
        };
    }

    private static Rarity fallbackRarity(String id) {
        if (id.startsWith("ROTTEN_") || id.startsWith("SKELETON_GRUNT_")) return Rarity.RARE;
        if (id.startsWith("ZOMBIE_SOLDIER_") || id.startsWith("ZOMBIE_KNIGHT_")
                || id.startsWith("ZOMBIE_COMMANDER_") || id.startsWith("ZOMBIE_LORD_")
                || id.startsWith("SKELETON_SOLDIER_") || id.startsWith("BOUNCY_")
                || id.startsWith("SKELETOR_") || id.startsWith("HEAVY_")
                || id.startsWith("SHADOW_ASSASSIN_") || id.startsWith("SPIRIT_")
                || id.startsWith("ADAPTIVE_") || id.startsWith("SNIPER_")
                || id.equals("PREMIUM_FLESH") || id.equals("MIMIC_FRAGMENT")
                || id.equals("DIAMOND_ATOM") || id.equals("SADAN_BROOCH")) return Rarity.EPIC;
        if (id.startsWith("SUPER_HEAVY_") || id.startsWith("SKELETON_MASTER_")
                || id.startsWith("SKELETON_LORD_") || id.startsWith("NECROMANCER_LORD_")
                || id.equals("GIANTS_SWORD") || id.equals("DARK_CLAYMORE")
                || id.equals("LIVID_DAGGER") || id.equals("SHADOW_FURY")
                || id.equals("LAST_BREATH") || id.equals("NECRON_HANDLE")
                || id.equals("MIDAS_JEWEL") || id.equals("SPIRIT_WING")
                || id.equals("SPIRIT_BONE") || id.equals("BONZO_STAFF")
                || id.equals("BONZO_MASK") || id.equals("SCARF_STUDIES")
                || id.equals("SCARF_GRIMOIRE") || id.equals("ICE_SPRAY_WAND")) return Rarity.LEGENDARY;
        if (id.equals("CRYPT_DREADLORD_SWORD") || id.equals("CONJURING_SWORD")
                || id.equals("MACHINE_GUN_BOW") || id.equals("BONZO_FRAGMENT")
                || id.equals("SCARF_FRAGMENT") || id.equals("THORN_FRAGMENT")
                || id.equals("LIVID_FRAGMENT") || id.equals("FEL_PEARL")
                || id.equals("EARTH_SHARD") || id.equals("WITHER_CATALYST")) return Rarity.RARE;
        if (id.equals("SILENT_DEATH") || id.equals("NECROMANCER_SWORD")
                || id.equals("WITHER_BLOOD") || id.equals("FEL_PEARL")) return Rarity.EPIC;
        return Rarity.RARE;
    }

    private static String fallbackDisplayName(String id) {
        String override = DISPLAY_NAME_OVERRIDES.get(id);
        if (override != null) return override;
        String[] parts = id.toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    private static String cleanMobName(String name) {
        if (name == null) return "";
        return name.replaceAll("(?i)<[^>]+>", " ")
                .replaceAll("§.", "")
                .replace("\u272F", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    private record EssenceSpec(String name, Rarity rarity) {}
}
