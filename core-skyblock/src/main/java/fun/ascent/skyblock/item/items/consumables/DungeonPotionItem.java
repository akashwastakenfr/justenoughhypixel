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
 * Dungeon Potion I - VII sold by Ophelia. Combines regeneration, strength,
 * crit, speed and defense bonuses into one consumable potion.
 */
public class DungeonPotionItem implements ItemDefinition {

    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};
    private static final String[] TIER_COLORS = {
            "<white>", "<white>", "<green>", "<green>", "<blue>", "<blue>", "<dark_purple>"
    };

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

    private int strength() {
        return tier >= 7 ? 40 : 20;
    }

    private int critChance() {
        return tier <= 2 ? 10 : (tier >= 7 ? 20 : 15);
    }

    private int critDamage() {
        return tier <= 2 ? 10 : (tier >= 7 ? 30 : 20);
    }

    private int speed() {
        return Math.min(15, 5 + (tier - 1) * 2);
    }

    private int defense() {
        return 5 * tier;
    }

    private double healthRegen() {
        return tier >= 7 ? 20 : tier * 2.5;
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

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .displayName(displayName())
                .description(
                        "<gray>Grants several dungeon potion effects",
                        "<gray>for <green>" + durationMinutes() + " minutes<gray> when consumed.",
                        "",
                        "<gray>Health Regen: <red>+" + (healthRegen() == Math.floor(healthRegen()) ? String.valueOf((int) healthRegen()) : healthRegen()),
                        "<gray>Strength: <red>+" + strength(),
                        "<gray>Crit Chance: <red>+" + critChance() + "%",
                        "<gray>Crit Damage: <red>+" + critDamage() + "%",
                        "<gray>Speed: <red>+" + speed(),
                        "<gray>Defense: <green>+" + defense())
                .consumable(true);
    }

    @Override
    public ItemAbility ability() {
        return null;
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        ItemStack held = player.getItemInMainHand();
        if (held.isAir()) return;
        String id = fun.ascent.skyblock.item.ItemNBT.getItemId(held);
        if (id == null || !id.equals(getItemId())) return;

        player.setItemInHand(PlayerHand.MAIN, held.withAmount(a -> a - 1));
        player.applyEffect("dungeon_potion", bonuses(), durationMinutes() * 60);
        if (player.getActiveProfileData() != null) {
            player.addHealth(player.maxStat(Stats.HEALTH));
            player.addMana(player.maxStat(Stats.INTELLIGENCE));
        }
        player.sendMessage(text(TIER_COLORS[tier - 1] + "Dungeon " + ROMAN[tier - 1] + " Potion <gray>effects applied for <green>"
                + durationMinutes() + " minutes<gray>!"));
        player.playSound(Sound.sound(Key.key("entity.player.burp"), Sound.Source.PLAYER, 1f, 1f));
        player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 1f, 1.4f));
    }
}
