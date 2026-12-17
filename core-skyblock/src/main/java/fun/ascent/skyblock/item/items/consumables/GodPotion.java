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

public class GodPotion implements ItemDefinition {

    private static final ItemAbility ABILITY = new ItemAbility(
            "God Potion", ItemAbility.AbilityType.RIGHT_CLICK,
            List.of("Grants a powerful collection of positive",
                    "effects for <green>24 hours<gray>."),
            0, 0, 0, 0
    );

    private static final Map<Stats, Double> BONUSES = createBonuses();

    private static Map<Stats, Double> createBonuses() {
        Map<Stats, Double> map = new EnumMap<>(Stats.class);
        map.put(Stats.HEALTH, 100.0);
        map.put(Stats.DEFENSE, 50.0);
        map.put(Stats.TRUE_DEFENSE, 10.0);
        map.put(Stats.STRENGTH, 75.0);
        map.put(Stats.CRITICAL_CHANCE, 25.0);
        map.put(Stats.CRITICAL_DAMAGE, 50.0);
        map.put(Stats.ATTACK_SPEED, 25.0);
        map.put(Stats.INTELLIGENCE, 100.0);
        map.put(Stats.ABILITY_DAMAGE, 10.0);
        map.put(Stats.SPEED, 100.0);
        map.put(Stats.MAGIC_FIND, 50.0);
        map.put(Stats.MINING_SPEED, 100.0);
        map.put(Stats.MINING_FORTUNE, 50.0);
        map.put(Stats.FARMING_FORTUNE, 50.0);
        map.put(Stats.FORAGING_FORTUNE, 50.0);
        map.put(Stats.FISHING_SPEED, 50.0);
        map.put(Stats.SEA_CREATURE_CHANCE, 10.0);
        map.put(Stats.PET_LUCK, 10.0);
        map.put(Stats.HEALTH_REGEN, 50.0);
        map.put(Stats.VITALITY, 20.0);
        map.put(Stats.MENDING, 20.0);
        map.put(Stats.RESPIRATION, 20.0);
        map.put(Stats.COLD_RESISTANCE, 20.0);
        map.put(Stats.HEAT_RESISTANCE, 20.0);
        map.put(Stats.TREASURE_CHANCE, 10.0);
        map.put(Stats.TROPHY_FISH_CHANCE, 10.0);
        map.put(Stats.DOUBLE_HOOK_CHANCE, 5.0);
        return map;
    }

    /** Shared stat bonuses used when restoring an active God Potion after a server transfer. */
    public static Map<Stats, Double> getBonuses() {
        return BONUSES;
    }

    @Override
    public String getItemId() {
        return "GOD_POTION";
    }

    @Override
    public ItemAbility ability() {
        return ABILITY;
    }

    @Override
    public SkyblockItem.Builder apply(SkyblockItem.Builder builder) {
        return builder
                .displayName("God Potion")
                .ability(ABILITY)
                .description("Grants a powerful collection of positive",
                        "effects for <green>24 hours<gray>.")
                .consumable(true);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        ItemStack held = player.getItemInMainHand();
        if (held.isAir()) return;
        String id = fun.ascent.skyblock.item.ItemNBT.getItemId(held);
        if (id != null && !id.equals("GOD_POTION") && !id.equals("GOD_POTION_2")) return;

        player.setItemInHand(PlayerHand.MAIN, held.withAmount(amount -> amount - 1));
        player.applyEffect("god_potion", BONUSES, 24 * 60 * 60);
        if (player.getActiveProfileData() != null) {
            player.addHealth(player.maxStat(Stats.HEALTH));
            player.addMana(player.maxStat(Stats.INTELLIGENCE));
        }
        player.sendMessage(text("<light_purple>God Potion <gray>effects applied for <green>24 hours<gray>!"));
        player.sendMessage(text("<gray>Use <yellow>/effects <gray>to view all active effects."));
        player.playSound(Sound.sound(Key.key("entity.player.burp"), Sound.Source.PLAYER, 1f, 1f));
        player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 1f, 1.4f));
    }
}
