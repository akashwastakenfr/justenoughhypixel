package fun.ascent.skyblock.accessories;

import fun.ascent.database.Database;
import fun.ascent.database.PlayerRepository;
import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.item.items.accessories.HealingAccessories;
import fun.ascent.skyblock.item.items.accessories.SpeedAccessories;
import fun.ascent.skyblock.item.items.accessories.ZombieAccessories;
import fun.ascent.skyblock.menus.BagsMenu;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Standalone probe for the Accessory Bag / Talismans feature.
 * Run with the :core-skyblock runtime classpath:
 * {@code java -cp <classpath> fun.ascent.skyblock.accessories.AccessoriesProbe}
 */
public final class AccessoriesProbe {

    private static int passed = 0;
    private static int failed = 0;

    private AccessoriesProbe() {
    }

    public static void main(String[] args) {
        try {
            probeRegistry();
            probeBonusComputation();
            probeItemDefinitionsAndStacks();
            probeTiers();
            probeMenuStructure();
            probePersistence();
            probePureHelpers();
        } catch (Throwable t) {
            failed++;
            System.out.println("[FAIL] probe crashed: " + t);
            t.printStackTrace(System.out);
        }
        System.out.println("=== AccessoriesProbe: " + passed + " passed, " + failed + " failed ===");
        if (failed > 0) System.exit(1);
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            passed++;
            System.out.println("[PASS] " + name + (detail.isEmpty() ? "" : " - " + detail));
        } else {
            failed++;
            System.out.println("[FAIL] " + name + (detail.isEmpty() ? "" : " - " + detail));
        }
    }

    private static void probeRegistry() {
        check("registry size", AccessoryRegistry.getAll().size() == 15, "size=" + AccessoryRegistry.getAll().size());
        expectAccessory("ZOMBIE_TALISMAN", Rarity.COMMON, 3);
        expectAccessory("ZOMBIE_RING", Rarity.UNCOMMON, 5);
        expectAccessory("ZOMBIE_ARTIFACT", Rarity.RARE, 8);
        expectAccessory("SPEED_TALISMAN", Rarity.COMMON, 3);
        expectAccessory("SPEED_RING", Rarity.UNCOMMON, 5);
        expectAccessory("SPEED_ARTIFACT", Rarity.RARE, 8);
        expectAccessory("INTIMIDATION_TALISMAN", Rarity.COMMON, 3);
        expectAccessory("INTIMIDATION_RING", Rarity.UNCOMMON, 5);
        expectAccessory("INTIMIDATION_ARTIFACT", Rarity.RARE, 8);
        expectAccessory("HEALING_TALISMAN", Rarity.COMMON, 3);
        expectAccessory("HEALING_RING", Rarity.UNCOMMON, 5);
        expectAccessory("FIRE_TALISMAN", Rarity.COMMON, 3);
        expectAccessory("LAVA_TALISMAN", Rarity.UNCOMMON, 5);
        expectAccessory("NIGHT_VISION_CHARM", Rarity.COMMON, 3);
        expectAccessory("BAT_PERSON_TALISMAN", Rarity.COMMON, 3);

        check("speed talisman +1 speed", AccessoryRegistry.get("SPEED_TALISMAN").stats().get(Stats.SPEED) == 1.0, "");
        check("speed ring +3 speed", AccessoryRegistry.get("SPEED_RING").stats().get(Stats.SPEED) == 3.0, "");
        check("speed artifact +5 speed", AccessoryRegistry.get("SPEED_ARTIFACT").stats().get(Stats.SPEED) == 5.0, "");
        check("healing talisman +2 vitality", AccessoryRegistry.get("HEALING_TALISMAN").stats().get(Stats.VITALITY) == 2.0, "");
        check("healing ring +4 vitality", AccessoryRegistry.get("HEALING_RING").stats().get(Stats.VITALITY) == 4.0, "");
        check("zombie reduction values",
                AccessoryRegistry.get("ZOMBIE_TALISMAN").effectValue() == 5
                        && AccessoryRegistry.get("ZOMBIE_RING").effectValue() == 10
                        && AccessoryRegistry.get("ZOMBIE_ARTIFACT").effectValue() == 15, "");
        check("intimidation levels",
                AccessoryRegistry.get("INTIMIDATION_TALISMAN").effectValue() == 1
                        && AccessoryRegistry.get("INTIMIDATION_RING").effectValue() == 5
                        && AccessoryRegistry.get("INTIMIDATION_ARTIFACT").effectValue() == 25, "");
    }

    private static void expectAccessory(String id, Rarity rarity, int ap) {
        Accessory accessory = AccessoryRegistry.get(id);
        check("registry " + id, accessory != null && accessory.rarity() == rarity && accessory.accessoryPower() == ap,
                accessory == null ? "missing" : accessory.rarity() + " AP=" + accessory.accessoryPower());
    }

    private static void probeBonusComputation() {
        Map<Stats, Double> single = AccessoryManager.computeBonuses(List.of("SPEED_RING"), 0);
        check("computeBonuses single stat", single.size() == 1 && single.get(Stats.SPEED) == 3.0, single.toString());

        Map<Stats, Double> multi = AccessoryManager.computeBonuses(
                List.of("SPEED_RING", "HEALING_TALISMAN", "ZOMBIE_TALISMAN", "UNKNOWN_ITEM"), 0);
        check("computeBonuses multi", multi.get(Stats.SPEED) == 3.0 && multi.get(Stats.VITALITY) == 2.0
                && multi.size() == 2, multi.toString());

        // Only the highest tier of a family counts (no stacking).
        Map<Stats, Double> speedFamily = AccessoryManager.computeBonuses(
                List.of("SPEED_TALISMAN", "SPEED_RING", "SPEED_ARTIFACT"), 0);
        check("speed family no stacking", speedFamily.get(Stats.SPEED) == 5.0, speedFamily.toString());

        Map<Stats, Double> healingFamily = AccessoryManager.computeBonuses(
                List.of("HEALING_TALISMAN", "HEALING_RING"), 0);
        check("healing family no stacking", healingFamily.get(Stats.VITALITY) == 4.0, healingFamily.toString());

        check("zombie family reduction highest",
                AccessoryManager.computeUndeadDamageReduction(List.of("ZOMBIE_TALISMAN", "ZOMBIE_ARTIFACT")) == 15.0, "");
        check("intimidation highest",
                AccessoryManager.computeIntimidationLevel(List.of("INTIMIDATION_TALISMAN", "INTIMIDATION_RING")) == 5, "");
        check("fire/lava/night vision effects",
                AccessoryManager.hasEffect(List.of("FIRE_TALISMAN"), AccessoryEffect.FIRE_IMMUNITY)
                        && AccessoryManager.hasEffect(List.of("LAVA_TALISMAN"), AccessoryEffect.LAVA_IMMUNITY)
                        && AccessoryManager.hasEffect(List.of("NIGHT_VISION_CHARM"), AccessoryEffect.NIGHT_VISION), "");

        // Bat Person Talisman: +2 Defense, Strength, Intelligence per summoned bat.
        Map<Stats, Double> bats = AccessoryManager.computeBonuses(List.of("BAT_PERSON_TALISMAN"), 3);
        check("bat person per bat", bats.get(Stats.DEFENSE) == 6.0 && bats.get(Stats.STRENGTH) == 6.0
                && bats.get(Stats.INTELLIGENCE) == 6.0, bats.toString());
        Map<Stats, Double> noBats = AccessoryManager.computeBonuses(List.of("BAT_PERSON_TALISMAN"), 0);
        check("bat person zero bats", noBats.isEmpty(), noBats.toString());

        // Accessory Power: highest tier of each family counts.
        int power = AccessoryManager.computeAccessoryPower(
                List.of("ZOMBIE_TALISMAN", "ZOMBIE_ARTIFACT", "SPEED_TALISMAN", "FIRE_TALISMAN", "ZOMBIE_ARTIFACT"));
        check("accessory power family dedup", power == 14, "power=" + power);
        check("accessory power empty", AccessoryManager.computeAccessoryPower(List.of("NOPE")) == 0, "");
    }

    private static String nameText(ItemStack stack) {
        var name = stack.get(net.minestom.server.component.DataComponents.CUSTOM_NAME);
        return name == null ? "" : PlainTextComponentSerializer.plainText().serialize(name);
    }

    private static String loreText(ItemStack stack) {
        List<net.kyori.adventure.text.Component> lore = stack.get(net.minestom.server.component.DataComponents.LORE);
        if (lore == null) return "";
        StringBuilder sb = new StringBuilder();
        for (net.kyori.adventure.text.Component line : lore) {
            if (sb.length() > 0) sb.append('|');
            sb.append(PlainTextComponentSerializer.plainText().serialize(line));
        }
        return sb.toString();
    }

    private static void probeItemDefinitionsAndStacks() {
        SkyblockItem.Builder builder = SkyblockItem.builder("SPEED_RING", Material.SUGAR, Rarity.UNCOMMON);
        SkyblockItem item = new SpeedAccessories.Ring().apply(builder).build();
        ItemStack stack = item.buildItemStack();
        String name = nameText(stack);
        check("speed ring definition name", name.contains("Speed Ring"), name);
        check("speed ring definition id tag", "SPEED_RING".equals(ItemNBT.getItemId(stack)), String.valueOf(ItemNBT.getItemId(stack)));
        String lore = loreText(stack);
        check("speed ring lore stats", lore.contains("Speed: +3") && lore.contains("Accessory Power: +3")
                && lore.contains("Works while in Accessory Bag!") && lore.contains("UNCOMMON ACCESSORY"), lore);
        check("speed ring item type", item.getItemType().isAccessory(), String.valueOf(item.getItemType()));

        SkyblockItem zombie = new ZombieAccessories.Artifact().apply(
                SkyblockItem.builder("ZOMBIE_ARTIFACT", Material.ZOMBIE_HEAD, Rarity.RARE)).build();
        String zombieLore = loreText(zombie.buildItemStack());
        check("zombie artifact definition lore", zombieLore.contains("15%") && zombieLore.contains("Undead")
                && zombieLore.contains("Accessory Power: +8"), zombieLore);

        SkyblockItem healing = new HealingAccessories.Talisman().apply(
                SkyblockItem.builder("HEALING_TALISMAN", Material.GHAST_TEAR, Rarity.COMMON)).build();
        check("healing talisman definition lore", loreText(healing.buildItemStack()).contains("Vitality: +2"), "");

        // Direct registry stack build used by /accessories give and the bag GUI.
        for (Accessory accessory : AccessoryRegistry.getAll()) {
            ItemStack built = AccessoryRegistry.buildItemStack(accessory.itemId());
            if (built == null || built.isAir() || !accessory.itemId().equals(ItemNBT.getItemId(built))) {
                check("registry buildStack " + accessory.itemId(), false, "invalid stack");
                return;
            }
        }
        check("registry buildStack all 15", true, "ok");
    }

    private static void probeTiers() {
        int[] expectedSlots = {3, 9, 15, 21, 27, 33, 39, 45};
        boolean ok = true;
        StringBuilder detail = new StringBuilder();
        for (int i = 0; i < expectedSlots.length; i++) {
            AccessoryBagTier tier = AccessoryBagTier.fromTier(i);
            detail.append(tier.slots()).append(' ');
            if (tier.tier() != i || tier.slots() != expectedSlots[i]) ok = false;
        }
        check("bag tiers 3/9/15/21/27/33/39/45", ok, detail.toString().trim());
        check("bag tier clamp low/high", AccessoryBagTier.fromTier(-5).tier() == 0
                && AccessoryBagTier.fromTier(999).tier() == AccessoryBagTier.maxTier(), "");
        check("bag tier upgrade costs", AccessoryBagTier.SMALL.costToNext() == 10_000
                && AccessoryBagTier.HUGE.next() == null && AccessoryBagTier.SMALL.next() == AccessoryBagTier.MEDIUM, "");
    }

    private static void probeMenuStructure() throws Exception {
        BagsMenu bags = new BagsMenu();
        AccessoryBagMenu accessoryBag = new AccessoryBagMenu();
        String bagsTitle = PlainTextComponentSerializer.plainText().serialize(bags.getTitle());
        String bagTitle = PlainTextComponentSerializer.plainText().serialize(accessoryBag.getTitle());
        check("BagsMenu constructs", bagsTitle.equals("Your Bags") && !bags.allowHotkeying(), bagsTitle);
        check("AccessoryBagMenu constructs", bagTitle.equals("Accessory Bag") && !accessoryBag.allowHotkeying(), bagTitle);
        check("AccessoryBagMenu slot mapping",
                AccessoryBagMenu.slotForIndex(0) == 0
                        && AccessoryBagMenu.slotForIndex(44) == 44
                        && AccessoryBagMenu.slotForIndex(45) == -1
                        && AccessoryBagMenu.indexForSlot(53) == -1
                        && AccessoryBagMenu.CLOSE_SLOT == 49
                        && AccessoryBagMenu.UPGRADE_SLOT == 50, "");

        Field bagsField = BagsMenu.class.getDeclaredField("BAGS");
        bagsField.setAccessible(true);
        Object[] bagInfos = (Object[]) bagsField.get(null);
        boolean hasAccessoryBag = false;
        for (Object info : bagInfos) {
            if (String.valueOf(info).contains("ACCESSORY_BAG")) hasAccessoryBag = true;
        }
        check("BagsMenu has Accessory Bag entry", hasAccessoryBag && bagInfos.length == 5, "entries=" + bagInfos.length);
    }

    private static void probePersistence() throws Exception {
        Path dir = Files.createTempDirectory("accessories-probe-");
        Path db = dir.resolve("probe.db");
        Database.connect(db.toString());
        try {
            UUID uuid = UUID.randomUUID();
            AccessoryManager.clearCache(uuid);
            check("fresh bag defaults", AccessoryManager.getTier(uuid) == 0
                    && AccessoryManager.getBagSlots(uuid) == 3
                    && AccessoryManager.getBagIds(uuid).isEmpty(), "");

            check("addToBag speed ring", AccessoryManager.addToBag(uuid, "SPEED_RING"), "");
            check("addToBag zombie talisman", AccessoryManager.addToBag(uuid, "ZOMBIE_TALISMAN"), "");
            check("addToBag healing talisman", AccessoryManager.addToBag(uuid, "HEALING_TALISMAN"), "");
            check("slot limit enforces 3 at tier 0", !AccessoryManager.addToBag(uuid, "FIRE_TALISMAN"), "");
            check("duplicate rejected", !AccessoryManager.addToBag(uuid, "SPEED_RING"), "");

            Object rawTier = PlayerRepository.getField(uuid, "skyblock.accessory_bag_tier", -1);
            Object rawList = PlayerRepository.getField(uuid, "skyblock.accessories", List.of());
            check("persist tier field", rawTier instanceof Number n && n.intValue() == 0, String.valueOf(rawTier));
            check("persist accessories field", rawList instanceof List<?> l
                    && l.equals(List.of("SPEED_RING", "ZOMBIE_TALISMAN", "HEALING_TALISMAN")), String.valueOf(rawList));
            check("bag power tier0", AccessoryManager.getAccessoryPower(uuid) == 11, "power=" + AccessoryManager.getAccessoryPower(uuid));

            // Simulate relog / server switch: drop cache and reload straight from PlayerRepository.
            AccessoryManager.clearCache(uuid);
            check("reload from repository", AccessoryManager.getTier(uuid) == 0
                    && AccessoryManager.getBagIds(uuid).equals(List.of("SPEED_RING", "ZOMBIE_TALISMAN", "HEALING_TALISMAN"))
                    && AccessoryManager.getAccessoryPower(uuid) == 11, "");

            AccessoryManager.setTier(uuid, 2);
            check("setTier persists", PlayerRepository.<Object>getField(uuid, "skyblock.accessory_bag_tier", -1) instanceof Number n && n.intValue() == 2, "");
            AccessoryManager.clearCache(uuid);
            check("tier reload slots", AccessoryManager.getTier(uuid) == 2 && AccessoryManager.getBagSlots(uuid) == 15, "");
            check("add zombie artifact", AccessoryManager.addToBag(uuid, "ZOMBIE_ARTIFACT"), "");
            check("add speed artifact", AccessoryManager.addToBag(uuid, "SPEED_ARTIFACT"), "");
            // active families: zombie artifact (8) + speed artifact (8) + healing talisman (5) = 21
            check("power family dedup persisted", AccessoryManager.getAccessoryPower(uuid) == 21,
                    "power=" + AccessoryManager.getAccessoryPower(uuid));
            String removed = AccessoryManager.removeFromBagAt(uuid, 0);
            check("removeFromBagAt returns id", "SPEED_RING".equals(removed), String.valueOf(removed));
            AccessoryManager.clearCache(uuid);
            List<String> reloaded = new ArrayList<>(AccessoryManager.getBagIds(uuid));
            check("remove persisted to repository", reloaded.size() == 4 && !reloaded.contains("SPEED_RING")
                    && PlayerRepository.<Object>getField(uuid, "skyblock.accessories", List.of()) instanceof List<?> l
                    && !l.contains("SPEED_RING"), reloaded.toString());

            // Sanitisation: unknown ids are ignored and out-of-range tier is clamped.
            PlayerRepository.setField(uuid, "skyblock.accessories", List.of("NOT_AN_ACCESSORY", "ZOMBIE_RING"));
            PlayerRepository.setField(uuid, "skyblock.accessory_bag_tier", 99);
            AccessoryManager.clearCache(uuid);
            check("sanitizes repo data", AccessoryManager.getTier(uuid) == AccessoryBagTier.maxTier()
                    && AccessoryManager.getBagIds(uuid).equals(List.of("ZOMBIE_RING"))
                    && AccessoryManager.getAccessoryPower(uuid) == 5, AccessoryManager.getBagIds(uuid).toString());

            // reapply(null) is a safe no-op for headless callers.
            AccessoryManager.reapply(null);
            check("reapply(null) safe", true, "ok");
        } finally {
            try {
                Database.close();
            } catch (Throwable ignored) {
            }
            try {
                Files.deleteIfExists(db);
                Files.deleteIfExists(dir);
            } catch (Exception ignored) {
            }
        }
    }

    private static void probePureHelpers() {
        check("reduceUndeadDamage null-safe", AccessoryManager.reduceUndeadDamage(null, 0) == 0, "");
        check("registry unknown null", AccessoryRegistry.get(null) == null && AccessoryRegistry.get("NOPE") == null, "");
        check("activeAccessories empty", AccessoryManager.activeAccessories(null).isEmpty(), "");
    }
}
