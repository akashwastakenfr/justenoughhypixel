package fun.ascent.skyblock.item.items.consumables;

import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.entity.PlayerHand;
import net.minestom.server.item.ItemStack;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static fun.ascent.common.StringUtility.text;

/**
 * Dungeon Potion I - VII sold by Ophelia. Exact Hypixel tier values:
 * Regen, Strength, Crit Chance/Damage, Speed, Defense and Archery.
 */
public class DungeonPotionItem implements ItemDefinition {

    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};
    private static final String[] TIER_COLORS = {
            "<white>", "<white>", "<green>", "<green>", "<blue>", "<blue>", "<dark_purple>"
    };
    private static final String[] ARCHERY_ROMAN = {"", "I", "II", "III"};

    private final int tier;

    public DungeonPotionItem(int tier) {
        this.tier = Math.max(1, Math.min(7, tier));
    }

    @Override
    public String getItemId() {
        return "DUNGEON_POTION_" + tier;
    }

    private String displayName() {
        return TIER_COLORS[tier - 1] + "Dungeon " + ROMAN[tier - 1] + " Potion";
    }

    private double healthRegen() {
        return switch (tier) {
            case 1 -> 2.5;
            case 2 -> 5.0;
            case 3, 4, 5 -> 7.5;
            default -> 10.0;
        };
    }

    private int strength() {
        return switch (tier) {
            case 7 -> 40;
            case 4, 5, 6 -> 30;
            default -> 20;
        };
    }

    private int critChance() {
        if (tier <= 2) return 10;
        if (tier <= 4) return 15;
        return 20;
    }

    private int critDamage() {
        if (tier <= 2) return 10;
        if (tier <= 4) return 20;
        return 30;
    }

    private int speed() {
        return switch (tier) {
            case 1 -> 5;
            case 2, 3, 4, 5 -> 10;
            default -> 15;
        };
    }

    private int defense() {
        return switch (tier) {
            case 1, 2 -> 5;
            case 3 -> 10;
            case 4, 5, 6 -> 15;
            default -> 20;
        };
    }

    private int archeryLevel() {
        return switch (tier) {
            case 4 -> 1;
            case 5 -> 2;
            case 6, 7 -> 3;
            default -> 0;
        };
    }

    private int durationMinutes() {
        return tier == 1 ? 20 : 40;
    }

    private Map<Stats, Double> bonuses() {
        Map<Stats, Double> map = new EnumMap<>(Stats.class);
        map.put(Stats.HEALTH_REGEN, healthRegen());
        map.put(Stats.STRENGTH, (double) strength());
        map.put(Stats.CRITICAL_CHANCE, (double) critChance());
        map.put(Stats.CRITICAL_DAMAGE, (double) critDamage());
        map.put(Stats.SPEED, (double) speed());
        map.put(Stats.DEFENSE, (double) defense());
        return map;
    }

    private String regenRoman() {
        return switch (tier) {
            case 1 -> "I";
            case 2 -> "II";
            case 3, 4, 5 -> "III";
            default -> "IV";
        };
    }

    private String strengthRoman() {
        return switch (tier) {
            case 7 -> "V";
            case 4, 5, 6 -> "IV";
            default -> "III";
        };
    }

    private String critRoman() {
        if (tier <= 2) return "I";
        if (tier <= 4) return "II";
        return "III";
    }

    private String speedRoman() {
        return switch (tier) {
            case 1 -> "I";
            case 2, 3, 4, 5 -> "II";
            default -> "III";
        };
    }

    private String defenseRoman() {
        return switch (tier) {
            case 1, 2 -> "I";
            case 3 -> "II";
            case 4, 5, 6 -> "III";
            default -> "V";
        };
    }

    private double regenBonus() {
        return healthRegen() - 100.0 > 0 ? healthRegen() : healthRegen();
    }

    private static String fmt(double value) {
        return value == Math.floor(value) ? String.valueOf((int) value) : String.valueOf(value);
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        String desc = "<gray>Grants several dungeon potion effects for <green>" + durationMinutes()
                + " minutes<gray> when consumed.\n\n"
                + "<gray>Regeneration <red>" + regenRoman() + "<gray>: <red>+<red>" + fmt(healthRegen()) + " Health Regen\n"
                + "<gray>Strength <red>" + strengthRoman() + "<gray>: <red>+" + strength() + " Strength\n"
                + "<gray>Critical <blue>" + critRoman() + "<gray>: <blue>+" + critChance() + "% Crit Chance, <blue>+" + critDamage() + "% Crit Damage\n"
                + "<gray>Speed <white>" + speedRoman() + "<gray>: <white>+" + speed() + " Speed\n"
                + "<gray>Defense <green>" + defenseRoman() + "<gray>: <green>+" + defense() + " Defense"
                + (archeryLevel() > 0 ? "\n<gray>Archery <gold>" + ARCHERY_ROMAN[archeryLevel()] + "<gray>: <gold>+" + (archeryLevel() * 12) + "% Bow Damage" : "")
                + "\n\n<yellow>Right-click to consume!";
        return builder
                .displayName(displayName())
                .description(desc.split("\n"))
                .consumable(true)
                .reforgeable(false);
    }

    @Override
    public ItemAbility ability() {
        return new ItemAbility("Dungeon Potion", ItemAbility.AbilityType.RIGHT_CLICK,
                List.of(), 0, 0, 0, 0);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        ItemStack held = player.getItemInMainHand();
        if (held.isAir()) return;
        String id = fun.ascent.skyblock.item.ItemNBT.getItemId(held);
        if (id == null || !id.equals(getItemId())) return;

        player.setItemInHand(PlayerHand.MAIN, held.withAmount(a -> a - 1));
        Map<Stats, Double> bonuses = new EnumMap<>(bonuses());
        if (archeryLevel() > 0) {
            bonuses.put(Stats.BONUS_DAMAGE, bonuses.getOrDefault(Stats.BONUS_DAMAGE, 0.0) + archeryLevel() * 12.0);
        }
        player.applyEffect("dungeon_potion", bonuses, durationMinutes() * 60);
        if (player.getActiveProfileData() != null) {
            player.addHealth(player.maxStat(Stats.HEALTH));
            player.addMana(player.maxMana());
        }
        player.updatePlayer();
        player.sendMessage(text(TIER_COLORS[tier - 1] + "Dungeon " + ROMAN[tier - 1] + " Potion <gray>effects applied for <green>"
                + durationMinutes() + " minutes<gray>!"));
        player.playSound(Sound.sound(Key.key("entity.player.burp"), Sound.Source.PLAYER, 1f, 1f));
        player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 1f, 1.4f));
    }
}
