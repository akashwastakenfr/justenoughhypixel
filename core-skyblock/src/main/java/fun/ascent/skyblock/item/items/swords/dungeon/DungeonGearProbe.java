package fun.ascent.skyblock.item.items.swords.dungeon;

import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.ItemType;
import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.item.items.armor.dungeon.AdaptiveArmor;
import fun.ascent.skyblock.item.items.armor.dungeon.BonzoMask;
import fun.ascent.skyblock.item.items.armor.dungeon.BouncyArmor;
import fun.ascent.skyblock.item.items.armor.dungeon.DungeonGoggles;
import fun.ascent.skyblock.item.items.armor.dungeon.HeavyArmor;
import fun.ascent.skyblock.item.items.armor.dungeon.MenderHelmets;
import fun.ascent.skyblock.item.items.armor.dungeon.ShadowAssassinArmor;
import fun.ascent.skyblock.item.items.armor.dungeon.SkeletonArmor;
import fun.ascent.skyblock.item.items.armor.dungeon.SkeletorArmor;
import fun.ascent.skyblock.item.items.armor.dungeon.SniperHelmet;
import fun.ascent.skyblock.item.items.armor.dungeon.SpiritGear;
import fun.ascent.skyblock.item.items.armor.dungeon.WitherArmorSets;
import fun.ascent.skyblock.item.items.armor.dungeon.ZombieArmor;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Static validation probe for the dungeon gear definitions. It does not need
 * a running server: every definition is applied to a dummy builder and the
 * resulting SkyblockItem/lore is checked.
 *
 * <p>Run via {@code main} or call {@link #validate()} from a test.</p>
 */
public final class DungeonGearProbe {

    public static final int EXPECTED_ARMOR = 86;
    public static final int EXPECTED_WEAPONS = 15;
    public static final int EXPECTED_TOTAL = EXPECTED_ARMOR + EXPECTED_WEAPONS;

    private DungeonGearProbe() {}

    public static List<ItemDefinition> armorDefinitions() {
        List<ItemDefinition> defs = new ArrayList<>();
        defs.addAll(ShadowAssassinArmor.all());
        defs.addAll(WitherArmorSets.all());
        defs.addAll(AdaptiveArmor.all());
        defs.add(new BonzoMask());
        defs.addAll(SpiritGear.all());
        defs.addAll(SkeletonArmor.all());
        defs.addAll(ZombieArmor.all());
        defs.addAll(HeavyArmor.all());
        defs.addAll(BouncyArmor.all());
        defs.addAll(SkeletorArmor.all());
        defs.addAll(MenderHelmets.all());
        defs.addAll(DungeonGoggles.all());
        defs.add(new SniperHelmet());
        return defs;
    }

    public static List<ItemDefinition> weaponDefinitions() {
        List<ItemDefinition> defs = new ArrayList<>();
        defs.addAll(WitherBlades.all());
        defs.add(new FlowerOfTruth());
        defs.add(new FelSword());
        defs.add(new AdaptiveBlade());
        defs.add(new BonzoStaff());
        defs.add(new SpiritSword());
        defs.add(new NecromancerSword());
        defs.add(new ZombieCommanderWhip());
        defs.add(new SoulstealerBow());
        defs.add(new MachineGunShortbow());
        defs.add(new SniperBow());
        defs.add(new EarthenBlade());
        return defs;
    }

    /**
     * @return human-readable problems; empty list means all checks passed.
     */
    public static List<String> validate() {
        List<String> errors = new ArrayList<>();
        List<ItemDefinition> armor = armorDefinitions();
        List<ItemDefinition> weapons = weaponDefinitions();
        if (armor.size() != EXPECTED_ARMOR) {
            errors.add("expected " + EXPECTED_ARMOR + " armor definitions but found " + armor.size());
        }
        if (weapons.size() != EXPECTED_WEAPONS) {
            errors.add("expected " + EXPECTED_WEAPONS + " weapon definitions but found " + weapons.size());
        }

        Map<String, ItemDefinition> byId = new LinkedHashMap<>();
        List<ItemDefinition> all = new ArrayList<>(armor);
        all.addAll(weapons);
        for (ItemDefinition def : all) {
            if (def == null) {
                errors.add("null definition in catalog");
                continue;
            }
            String id = def.getItemId();
            String cls = def.getClass().getName();
            if (id == null || id.isBlank()) {
                errors.add(cls + ": blank item id");
                continue;
            }
            ItemDefinition previous = byId.putIfAbsent(id, def);
            if (previous != null) {
                errors.add("duplicate id " + id + " in " + previous.getClass().getName() + " and " + cls);
            }

            SkyblockItem.Builder builder = SkyblockItem.builder(id, Material.PAPER, Rarity.LEGENDARY);
            builder = def.apply(builder);
            if (builder == null) {
                errors.add(cls + ": apply() returned null builder");
                continue;
            }
            SkyblockItem item;
            try {
                item = builder.build();
            } catch (RuntimeException ex) {
                errors.add(cls + ": build() threw " + ex);
                continue;
            }
            if (item.getDisplayName() == null || item.getDisplayName().isBlank()) {
                errors.add(cls + ": missing displayName");
            }
            if (item.getItemType() == null || item.getItemType() == ItemType.NONE) {
                errors.add(cls + ": missing itemType");
            }
            if (item.getBaseStats().isEmpty()) {
                errors.add(cls + ": missing base stats");
            }

            ItemAbility ability = def.ability();
            if (ability != null) {
                if (ability.abilityName() == null || ability.abilityName().isBlank()) {
                    errors.add(cls + ": ability has blank name");
                }
                if (ability.abilityType() == null) {
                    errors.add(cls + ": ability has null type");
                }
            }

            try {
                ItemStack stack = item.buildItemStack();
                if (stack.isAir()) {
                    errors.add(cls + ": built air item stack");
                } else {
                    List<?> lore = stack.get(net.minestom.server.component.DataComponents.LORE);
                    String loreText = lore == null ? "" : lore.toString();
                    if (!loreText.contains("DUNGEON")) {
                        errors.add(cls + ": lore is missing DUNGEON marker");
                    }
                    if (!loreText.contains(item.getDisplayName())) {
                        errors.add(cls + ": lore is missing display name");
                    }
                }
            } catch (RuntimeException ex) {
                errors.add(cls + ": buildItemStack() threw " + ex);
            }
        }

        // Cross-check a few high-value stats/abilities that must stay exact.
        expectStat(errors, byId, "SHADOW_ASSASSIN_HELMET", "HEALTH", 160);
        expectStat(errors, byId, "SHADOW_ASSASSIN_CHESTPLATE", "HEALTH", 240);
        expectStat(errors, byId, "POWER_WITHER_CHESTPLATE", "STRENGTH", 40);
        expectStat(errors, byId, "WISE_WITHER_HELMET", "INTELLIGENCE", 400);
        expectStat(errors, byId, "TANK_WITHER_CHESTPLATE", "DEFENSE", 275);
        expectStat(errors, byId, "SPEED_WITHER_BOOTS", "SPEED", 30);
        expectStat(errors, byId, "ADAPTIVE_LEGGINGS", "DEFENSE", 65);
        expectStat(errors, byId, "BONZO_MASK", "INTELLIGENCE", 100);
        expectStat(errors, byId, "ZOMBIE_KNIGHT_BOOTS", "SPEED", 5);
        expectStat(errors, byId, "VALKYRIE", "FEROCITY", 60);
        expectStat(errors, byId, "ASTRAEA", "TRUE_DEFENSE", 20);
        expectStat(errors, byId, "SCYLLA", "CRITICAL_CHANCE", 12);
        expectStat(errors, byId, "FLOWER_OF_TRUTH", "STRENGTH", 300);
        expectStat(errors, byId, "BONZO_STAFF", "INTELLIGENCE", 250);
        expectStat(errors, byId, "SPIRIT_SWORD", "DAMAGE", 210);
        expectStat(errors, byId, "NECROMANCER_SWORD", "DEFENSE", 125);
        expectStat(errors, byId, "MACHINE_GUN_BOW", "DAMAGE", 75);
        expectStat(errors, byId, "SNIPER_BOW", "CRITICAL_DAMAGE", 1);

        return errors;
    }

    private static void expectStat(List<String> errors, Map<String, ItemDefinition> byId,
                                    String id, String statName, double expected) {
        ItemDefinition def = byId.get(id);
        if (def == null) {
            errors.add("missing expected id " + id);
            return;
        }
        SkyblockItem item = def.apply(SkyblockItem.builder(id, Material.PAPER, Rarity.LEGENDARY)).build();
        double actual = item.getBaseStats().getOrDefault(
                fun.ascent.skyblock.player.stats.Stats.valueOf(statName.toUpperCase(java.util.Locale.ROOT)), Double.NaN);
        if (Double.isNaN(actual) || Math.abs(actual - expected) > 1e-6) {
            errors.add(id + ": expected " + statName + "=" + expected + " but was " + actual);
        }
    }

    public static void main(String[] args) {
        List<String> errors = validate();
        if (errors.isEmpty()) {
            System.out.println("[DungeonGearProbe] OK: " + armorDefinitions().size() + " armor + "
                    + weaponDefinitions().size() + " weapons = " + (armorDefinitions().size() + weaponDefinitions().size())
                    + " dungeon gear definitions validated.");
        } else {
            System.err.println("[DungeonGearProbe] FAILED with " + errors.size() + " problem(s):");
            for (String error : errors) {
                System.err.println(" - " + error);
            }
            System.exit(1);
        }
    }
}
