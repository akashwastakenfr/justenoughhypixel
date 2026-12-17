package fun.ascent.skyblock.item.items.consumables;

import fun.ascent.skyblock.item.ItemAbility;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.ItemDefinition;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.skill.SkillType;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.entity.PlayerHand;
import net.minestom.server.item.ItemStack;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import static fun.ascent.common.StringUtility.text;

public class GodPotion implements ItemDefinition {

    private static final String SKIN_VALUE = "ewogICJ0aW1lc3RhbXAiIDogMTYxODg1NzI1NzU4NywKICAicHJvZmlsZUlkIiA6ICI0ZjU2ZTg2ODk2OGU0ZWEwYmNjM2M2NzRlNzQ3ODdjOCIsCiAgInByb2ZpbGVOYW1lIiA6ICJDVUNGTDE1IiwKICAic2lnbmF0dXJlUmVxdWlyZWQiIDogdHJ1ZSwKICAidGV4dHVyZXMiIDogewogICAgIlNLSU4iIDogewogICAgICAidXJsIiA6ICJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlLzYwMjI2ZDRjMWQzMGZiZWJlY2FlOTM5ZGE5MDA2MDNlNGNkMGZlZDg1OTJhMWJiM2UxMWY5YWM5MjM5MWE0NWEiLAogICAgICAibWV0YWRhdGEiIDogewogICAgICAgICJtb2RlbCIgOiAic2xpbSIKICAgICAgfQogICAgfQogIH0KfQ==";

    private static final String[] DRINK_SOUNDS = {"SIP!", "GULP!", "SLURP!", "CHUGALUG!"};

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
        map.put(Stats.ABSORPTION, 375.0);
        map.put(Stats.DEFENSE, 66.0);
        map.put(Stats.TRUE_DEFENSE, 20.0);
        map.put(Stats.STRENGTH, 98.75);
        map.put(Stats.CRITICAL_CHANCE, 25.0);
        map.put(Stats.CRITICAL_DAMAGE, 80.0);
        map.put(Stats.FEROCITY, 2.0);
        map.put(Stats.INTELLIGENCE, 100.0);
        map.put(Stats.HEALTH_REGEN, 31.5);
        map.put(Stats.SPEED, 228.0);
        map.put(Stats.MINING_SPEED, 200.0);
        map.put(Stats.MAGIC_FIND, 10.0);
        map.put(Stats.PET_LUCK, 20.0);
        map.put(Stats.MINING_FORTUNE, 25.0);
        map.put(Stats.COMBAT_WISDOM, 30.0);
        map.put(Stats.FARMING_WISDOM, 20.0);
        map.put(Stats.FISHING_WISDOM, 20.0);
        map.put(Stats.MINING_WISDOM, 20.0);
        map.put(Stats.FORAGING_WISDOM, 20.0);
        map.put(Stats.ENCHANTING_WISDOM, 20.0);
        map.put(Stats.ALCHEMY_WISDOM, 20.0);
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
        builder.skinValue(SKIN_VALUE);
        // Do not add ABILITY to the tooltip: God Potion shows potion description +
        // "Right-click to consume!", while ability() still routes right-click use.
        return builder
                .displayName("God Potion")
                .consumable(true)
                .reforgeable(false);
    }

    @Override
    public void onRightClick(SkyblockPlayer player) {
        if (player.isDungeonPaused() || player.isInDungeon()) {
            player.sendMessage(text("<red>You cannot drink God Potions inside The Catacombs!"));
            return;
        }
        ItemStack held = player.getItemInMainHand();
        if (held.isAir()) return;
        String id = fun.ascent.skyblock.item.ItemNBT.getItemId(held);
        if (id != null && !id.equals("GOD_POTION") && !id.equals("GOD_POTION_2")) return;

        int alchemyLevel = 0;
        if (player.getSkillData() != null) {
            alchemyLevel = player.getSkillData().getLevel(SkillType.ALCHEMY);
        }
        long baseMs = Math.round((12.0 + 0.24 * alchemyLevel) * 3600.0 * 1000.0);
        long existingRemaining = Math.max(0L, player.getEffectExpiries().getOrDefault("god_potion", 0L) - System.currentTimeMillis());
        long maxMs = 192L * 3600L * 1000L;
        if (existingRemaining > 0 && existingRemaining + baseMs > maxMs) {
            player.sendMessage(text("<red>You can't handle that much Godly power at once!"));
            return;
        }
        long totalMs = Math.min(maxMs, existingRemaining + baseMs);
        int totalSeconds = (int) Math.max(1L, (totalMs + 999L) / 1000L);

        player.setItemInHand(PlayerHand.MAIN, held.withAmount(amount -> amount - 1));
        player.applyEffect("god_potion", BONUSES, totalSeconds);
        if (player.getActiveProfileData() != null) {
            player.addHealth(player.maxStat(Stats.HEALTH));
            player.addMana(player.maxMana());
            // Refill the Absorption shield immediately on (re)drink.
            player.setAbsorptionShield(player.maxStat(Stats.ABSORPTION));
        }
        player.updatePlayer();
        long totalMinutes = Math.round(totalMs / 60000.0);
        long hours = totalMinutes / 60;
        long minutes = totalMinutes % 60;
        String drink = DRINK_SOUNDS[ThreadLocalRandom.current().nextInt(DRINK_SOUNDS.length)];
        player.sendMessage(text("<light_purple>" + drink + "! <gray>The God Potion grants you powers for <green>"
                + hours + "h " + minutes + "m<gray>!"));
        player.sendMessage(text("<gray>Use <yellow>/effects <gray>to view all active effects."));
        player.playSound(Sound.sound(Key.key("entity.player.burp"), Sound.Source.PLAYER, 1f, 1f));
        player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 1f, 1.4f));
    }
}
