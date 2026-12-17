package fun.ascent.skyblock.brewing;

import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.network.NetworkBuffer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pure logic + item serialization probes; also callable in-game via /brewing test. */
public final class BrewingSelfTest {

    private BrewingSelfTest() {}

    public static List<String> run() {
        List<String> fail = new ArrayList<>();
        check(fail, "water+wart->awkward",
                PotionState.awkward().equals(BrewingRecipes.resolve(PotionState.water(), Material.NETHER_WART)));
        check(fail, "water+sugar invalid",
                BrewingRecipes.resolve(PotionState.water(), Material.SUGAR) == null);
        check(fail, "awkward+redstone invalid",
                BrewingRecipes.resolve(PotionState.awkward(), Material.REDSTONE) == null);

        for (PotionKind kind : PotionKind.values()) {
            if (!kind.isEffect()) continue;
            PotionState base = PotionState.base(kind);
            PotionState out = BrewingRecipes.resolve(PotionState.awkward(), kind.getIngredient());
            check(fail, "awkward+" + kind.getIngredient() + "->" + kind, base.equals(out));
            check(fail, "base duration " + kind, kind.isInstant() ? base.durationSeconds() == 0 : base.durationSeconds() == 180);
            check(fail, "stats non-null " + kind, kind.statBonuses(1) != null);
        }

        PotionState speed = PotionState.base(PotionKind.SPEED);
        PotionState longSpeed = new PotionState(PotionKind.SPEED, 1, true, false);
        PotionState speed2 = new PotionState(PotionKind.SPEED, 2, false, false);
        PotionState splashSpeed = new PotionState(PotionKind.SPEED, 1, false, true);
        check(fail, "speed+redstone->long", longSpeed.equals(BrewingRecipes.resolve(speed, Material.REDSTONE)));
        check(fail, "speed+enchanted_redstone->long",
                longSpeed.equals(BrewingRecipes.resolve(speed, Material.REDSTONE, "ENCHANTED_REDSTONE")));
        check(fail, "speed+redstone_lamp->long",
                longSpeed.equals(BrewingRecipes.resolve(speed, Material.REDSTONE_LAMP, "ENCHANTED_REDSTONE_LAMP")));
        check(fail, "speed+glowstone->II", speed2.equals(BrewingRecipes.resolve(speed, Material.GLOWSTONE_DUST)));
        check(fail, "speed+enchanted_glowstone_dust->II",
                speed2.equals(BrewingRecipes.resolve(speed, Material.GLOWSTONE_DUST, "ENCHANTED_GLOWSTONE_DUST")));
        check(fail, "speed+enchanted_glowstone->II",
                speed2.equals(BrewingRecipes.resolve(speed, Material.GLOWSTONE, "ENCHANTED_GLOWSTONE")));
        check(fail, "long+glowstone invalid", BrewingRecipes.resolve(longSpeed, Material.GLOWSTONE_DUST) == null);
        check(fail, "II+redstone invalid", BrewingRecipes.resolve(speed2, Material.REDSTONE) == null);
        check(fail, "speed+gunpowder->splash", splashSpeed.equals(BrewingRecipes.resolve(speed, Material.GUNPOWDER)));
        check(fail, "speed+dragon_breath->splash", splashSpeed.equals(BrewingRecipes.resolve(speed, Material.DRAGON_BREATH)));
        check(fail, "long+splash allowed",
                new PotionState(PotionKind.SPEED, 1, true, true).equals(BrewingRecipes.resolve(longSpeed, Material.GUNPOWDER)));

        check(fail, "long duration", longSpeed.durationSeconds() == 480);
        check(fail, "II duration", speed2.durationSeconds() == 120);
        check(fail, "healing instant", PotionState.base(PotionKind.HEALING).durationText().equals("Instant"));

        // Stats / vanilla effect values
        Map<Stats, Double> s1 = PotionKind.SPEED.statBonuses(1);
        Map<Stats, Double> s2 = PotionKind.SPEED.statBonuses(2);
        check(fail, "speed I +5", Double.valueOf(5.0).equals(s1.get(Stats.SPEED)));
        check(fail, "speed II +10", Double.valueOf(10.0).equals(s2.get(Stats.SPEED)));
        check(fail, "crit bonuses", PotionKind.CRITICAL.statBonuses(2).get(Stats.CRITICAL_CHANCE) == 10.0
                && PotionKind.CRITICAL.statBonuses(2).get(Stats.CRITICAL_DAMAGE) == 20.0);
        check(fail, "regen vanilla", hasVanilla(PotionKind.REGENERATION, 1, 180, "regeneration"));
        check(fail, "resistance vanilla", hasVanilla(PotionKind.RESISTANCE, 1, 180, "resistance"));
        check(fail, "fire res vanilla", hasVanilla(PotionKind.FIRE_RESISTANCE, 1, 480, "fire_resistance"));
        check(fail, "night vision vanilla", hasVanilla(PotionKind.NIGHT_VISION, 1, 180, "night_vision"));
        check(fail, "water breathing vanilla", hasVanilla(PotionKind.WATER_BREATHING, 1, 180, "water_breathing"));
        check(fail, "healing instant vanilla", hasVanilla(PotionKind.HEALING, 1, 0, "instant_health"));
        check(fail, "stamina jump boost", hasVanilla(PotionKind.STAMINA, 1, 180, "jump_boost"));

        // State serialization
        for (PotionKind kind : PotionKind.values()) {
            PotionState st = new PotionState(kind, kind.isEffect() ? 2 : 1, false, kind.isEffect() && kind != PotionKind.AWKWARD);
            check(fail, "state roundtrip " + kind, st.equals(PotionState.parse(st.serialize())));
        }
        check(fail, "parse invalid null", PotionState.parse("garbage") == null);
        check(fail, "level2 drops extended", !new PotionState(PotionKind.SPEED, 2, true, false).extended());

        // Give-token parser
        check(fail, "give speed", speed.equals(BrewingItems.parseGiveToken("speed")));
        check(fail, "give speed2", speed2.equals(BrewingItems.parseGiveToken("speed2")));
        check(fail, "give long_speed", longSpeed.equals(BrewingItems.parseGiveToken("long_speed")));
        check(fail, "give splash_speed2",
                new PotionState(PotionKind.SPEED, 2, false, true).equals(BrewingItems.parseGiveToken("splash_speed2")));
        check(fail, "give awkward", PotionState.awkward().equals(BrewingItems.parseGiveToken("awkward")));
        check(fail, "give water", PotionState.water().equals(BrewingItems.parseGiveToken("water")));
        check(fail, "give invalid", BrewingItems.parseGiveToken("notapotion") == null);

        // Item stack creation + NBT roundtrip
        List<PotionState> samples = List.of(PotionState.water(), PotionState.awkward(), speed, longSpeed, speed2, splashSpeed,
                PotionState.base(PotionKind.HEALING), PotionState.base(PotionKind.FIRE_RESISTANCE));
        for (PotionState sample : samples) {
            ItemStack stack = BrewingItems.createStack(sample);
            check(fail, "stack id " + sample, "BREWING_POTION".equals(ItemNBT.getItemId(stack)));
            check(fail, "stack skyblock " + sample, ItemNBT.isSkyblockItem(stack));
            check(fail, "stack state " + sample, sample.equals(BrewingItems.getState(stack)));
            check(fail, "stack amount 1 " + sample, stack.amount() == 1);
            ItemStack decoded = bufferRoundtrip(stack);
            check(fail, "stack buffer roundtrip " + sample, sample.equals(BrewingItems.getState(decoded)));
            check(fail, "buffer amount " + sample, decoded.amount() == 1);
            check(fail, "bag allowed " + sample, BrewingItems.isBagAllowed(stack));
        }
        check(fail, "splash material", BrewingItems.createStack(splashSpeed).material() == Material.SPLASH_POTION);
        check(fail, "potion material", BrewingItems.createStack(speed).material() == Material.POTION);
        check(fail, "non potion rejected by bag", !BrewingItems.isBagAllowed(ItemStack.of(Material.DIAMOND, 1)));

        // Potion bag encode/decode roundtrip
        ItemStack[] bag = PotionBagData.empty();
        bag[0] = BrewingItems.createStack(speed);
        bag[5] = BrewingItems.createStack(splashSpeed);
        bag[26] = BrewingItems.createStack(longSpeed);
        ItemStack[] decodedBag = PotionBagData.decode(PotionBagData.encode(bag));
        check(fail, "bag slot 0", speed.equals(BrewingItems.getState(decodedBag[0])));
        check(fail, "bag slot 5", splashSpeed.equals(BrewingItems.getState(decodedBag[5])));
        check(fail, "bag slot 26", longSpeed.equals(BrewingItems.getState(decodedBag[26])));
        check(fail, "bag other empty", decodedBag[1].isAir());
        check(fail, "bag count encode", PotionBagData.encode(bag).split(";").length == 3);
        PotionBagData.save(UUID.randomUUID(), bag);
        check(fail, "universal tokens known", BrewingItems.normalizeUniversalToken("book_of_stats") != null
                && BrewingItems.normalizeUniversalToken("enchanted_redstone") != null);
        check(fail, "recipe lines nonempty", !BrewingRecipes.recipeLines().isEmpty());

        fail.addAll(BrewingMenu.layoutProblems());
        return fail;
    }

    private static boolean hasVanilla(PotionKind kind, int level, int duration, String key) {
        for (PotionKind.VanillaEffect effect : kind.vanillaEffects(level, duration)) {
            if (effect.key().equals(key) && effect.durationTicks() >= 1) return true;
        }
        return false;
    }

    private static ItemStack bufferRoundtrip(ItemStack stack) {
        try {
            byte[] bytes = NetworkBuffer.makeArray(buffer -> buffer.write(ItemStack.NETWORK_TYPE, stack));
            NetworkBuffer in = NetworkBuffer.wrap(bytes, 0, bytes.length);
            return in.read(ItemStack.NETWORK_TYPE);
        } catch (Throwable t) {
            return ItemStack.AIR;
        }
    }

    private static void check(List<String> fail, String name, boolean ok) {
        if (!ok) fail.add(name);
    }
}
