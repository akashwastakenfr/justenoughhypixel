package fun.ascent.skyblock.dungeon.gui;

import fun.ascent.common.StringUtility;
import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.item.ItemRegistry;
import fun.ascent.skyblock.item.SkyblockItem;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.color.Color;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.item.component.PotionContents;
import net.minestom.server.item.component.TooltipDisplay;
import net.minestom.server.potion.PotionType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static fun.ascent.common.StringUtility.text;
import static net.minestom.server.component.DataComponents.ATTRIBUTE_MODIFIERS;
import static net.minestom.server.component.DataComponents.CUSTOM_NAME;
import static net.minestom.server.component.DataComponents.LORE;
import static net.minestom.server.component.DataComponents.POTION_CONTENTS;
import static net.minestom.server.component.DataComponents.TOOLTIP_DISPLAY;
import static net.minestom.server.component.DataComponents.UNBREAKABLE;

/**
 * Ophelia's shop, matching the current Hypixel "Ophelia" chest GUI layout
 * (slots 10-16 potions, 19-25 weapons/arrows, 28-34 helmets/TNT,
 * 37-40 chestplates/Dungeonbreaker, 49-51 utility buttons).
 */
public final class OpheliaShopMenu {

    private record ShopEntry(int slot, String itemId, String display, Material material, int amount,
                             long price, int potionColor, List<String> lore) {}

    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};

    /** -1 for non-potion entries. */
    private static final int[] POTION_COLORS = {
            0xC8D8FF, // I   pale blue
            0x7CD9E6, // II  aqua
            0x5FD35F, // III green
            0x2E9E4F, // IV  dark green
            0x4D7CFF, // V   blue
            0x2A3FB8, // VI  dark blue
            0xA64DFF  // VII purple
    };

    private static final List<ShopEntry> ENTRIES = List.of(
            new ShopEntry(10, "DUNGEON_POTION_1", "§fDungeon I Potion", Material.POTION, 1, 5_000,
                    POTION_COLORS[0], potionLore(1, 5_000)),
            new ShopEntry(11, "DUNGEON_POTION_2", "§fDungeon II Potion", Material.POTION, 1, 10_000,
                    POTION_COLORS[1], potionLore(2, 10_000)),
            new ShopEntry(12, "DUNGEON_POTION_3", "§aDungeon III Potion", Material.POTION, 1, 15_000,
                    POTION_COLORS[2], potionLore(3, 15_000)),
            new ShopEntry(13, "DUNGEON_POTION_4", "§aDungeon IV Potion", Material.POTION, 1, 20_000,
                    POTION_COLORS[3], potionLore(4, 20_000)),
            new ShopEntry(14, "DUNGEON_POTION_5", "§9Dungeon V Potion", Material.POTION, 1, 25_000,
                    POTION_COLORS[4], potionLore(5, 25_000)),
            new ShopEntry(15, "DUNGEON_POTION_6", "§9Dungeon VI Potion", Material.POTION, 1, 30_000,
                    POTION_COLORS[5], potionLore(6, 30_000)),
            new ShopEntry(16, "DUNGEON_POTION_7", "§5Dungeon VII Potion", Material.POTION, 1, 35_000,
                    POTION_COLORS[6], potionLore(7, 35_000)),

            new ShopEntry(19, "SUPER_CLEAVER", "§9Super Cleaver", Material.IRON_SWORD, 1, 80_000, -1, List.of(
                    "§7Gear Score: §d141 §8(155)",
                    "§7Damage: §c+105 §8(+115.5)",
                    "§7Strength: §c+20 §8(+22)",
                    "§7Crit Damage: §9+20% §8(+22%)",
                    "",
                    "§6Ability: Cleave ",
                    "§7When hitting an entity, monsters in a §a3 §7block",
                    "§7range will be hit for a portion of that damage",
                    "§7too.",
                    "",
                    "§8This item can be reforged!",
                    "§9§lRARE DUNGEON SWORD",
                    "",
                    "§7Cost",
                    "§680,000 Coins",
                    "§aCleaver",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(20, "HYPER_CLEAVER", "§5Hyper Cleaver", Material.DIAMOND_SWORD, 1, 800_000, -1, List.of(
                    "§7Gear Score: §d375 §8(411)",
                    "§7Damage: §c+175 §8(+192.5)",
                    "§7Strength: §c+100 §8(+110)",
                    "§7Crit Damage: §9+100% §8(+110%)",
                    "",
                    "§6Ability: Cleave ",
                    "§7When hitting an entity, monsters in a §a4 §7block",
                    "§7range will be hit for a portion of that damage",
                    "§7too.",
                    "",
                    "§8This item can be reforged!",
                    "§4❣ §cRequires The Catacombs Floor III Completion.",
                    "§5§lEPIC DUNGEON SWORD",
                    "",
                    "§7Cost",
                    "§6800,000 Coins",
                    "§9Super Cleaver",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(21, "GIANT_CLEAVER", "§6Giant Cleaver", Material.NETHERITE_SWORD, 1, 5_000_000, -1, List.of(
                    "§7Gear Score: §d501 §8(546)",
                    "§7Damage: §c+235 §8(+258.5)",
                    "§7Strength: §c+120 §8(+132)",
                    "§7Crit Damage: §9+120% §8(+132%)",
                    "",
                    "§6Ability: Cleave ",
                    "§7When hitting an entity, monsters in a §a5 §7block",
                    "§7range will be hit for a portion of that damage",
                    "§7too.",
                    "",
                    "§8This item can be reforged!",
                    "§4❣ §cRequires The Catacombs Floor VI Completion.",
                    "§6§lLEGENDARY DUNGEON SWORD",
                    "",
                    "§7Cost",
                    "§65,000,000 Coins",
                    "§5Hyper Cleaver",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(22, "UNDEAD_BOW", "§9Undead Bow", Material.BOW, 1, 80_000, -1, List.of(
                    "§7Gear Score: §d80 §8(88)",
                    "§7Damage: §c+80 §8(+88)",
                    "",
                    "§7Deals §a+100% §7damage to §2☠ Undead",
                    "§7mobs.",
                    "",
                    "§8This item can be reforged!",
                    "§9§lRARE DUNGEON BOW",
                    "",
                    "§7Cost",
                    "§680,000 Coins",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(23, "SUPER_UNDEAD_BOW", "§5Super Undead Bow", Material.BOW, 1, 800_000, -1, List.of(
                    "§7Gear Score: §d260 §8(282)",
                    "§7Damage: §c+220 §8(+242)",
                    "",
                    "§7Deals §a+100% §7damage to §2☠ Undead",
                    "§7mobs.",
                    "",
                    "§7Your arrows have a §e25% §7chance to",
                    "§7bounce to another target after it",
                    "§7hits something.",
                    "",
                    "§8This item can be reforged!",
                    "§4❣ §cRequires The Catacombs Floor III Completion.",
                    "§5§lEPIC DUNGEON BOW",
                    "",
                    "§7Cost",
                    "§6800,000 Coins",
                    "§9Undead Bow",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(24, "DEATH_BOW", "§5Death Bow", Material.BOW, 1, 5_000_000, -1, List.of(
                    "§7Gear Score: §d340 §8(370)",
                    "§7Damage: §c+300 §8(+330)",
                    "",
                    "§7Deals §a+100% §7damage to §2☠ Undead",
                    "§7mobs.",
                    "",
                    "§7Your arrows have a §e50% §7chance to",
                    "§7bounce to another target after it",
                    "§7hits something.",
                    "",
                    "§8This item can be reforged!",
                    "§4❣ §cRequires The Catacombs Floor VI Completion.",
                    "§5§lEPIC DUNGEON BOW",
                    "",
                    "§7Cost",
                    "§65,000,000 Coins",
                    "§5Super Undead Bow",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(25, "FLINT_ARROW", "§fFlint Arrow", Material.ARROW, 1, 5, -1, List.of(
                    "§7Damage: §c+1",
                    "",
                    "§8Stats added when shot!",
                    "§f§lCOMMON ARROW",
                    "",
                    "§7Cost",
                    "§65 Coins",
                    "",
                    "§eClick to trade!",
                    "§eRight-click for more trading",
                    "§eoptions!"
            )),

            new ShopEntry(28, "DARK_GOGGLES", "§9Dark Goggles", Material.LEATHER_HELMET, 1, 80_000, -1, List.of(
                    "§7Gear Score: §d100 §8(108)",
                    "§7Intelligence: §b+150 §8(+165)",
                    "§7Ability Damage: §c+25% §8(+25%)",
                    "",
                    "§8This item can be reforged!",
                    "§9§lRARE DUNGEON HELMET",
                    "",
                    "§7Cost",
                    "§680,000 Coins",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(29, "SHADOW_GOGGLES", "§5Shadow Goggles", Material.LEATHER_HELMET, 1, 800_000, -1, List.of(
                    "§7Gear Score: §d195 §8(205)",
                    "§7Intelligence: §b+200 §8(+220)",
                    "§7Ability Damage: §c+35% §8(+35%)",
                    "",
                    "§8This item can be reforged!",
                    "§4❣ §cRequires The Catacombs Floor III Completion.",
                    "§5§lEPIC DUNGEON HELMET",
                    "",
                    "§7Cost",
                    "§6800,000 Coins",
                    "§9Dark Goggles",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(30, "WITHER_GOGGLES", "§5Wither Goggles", Material.LEATHER_HELMET, 1, 5_000_000, -1, List.of(
                    "§7Gear Score: §d255 §8(270)",
                    "§7Intelligence: §b+300 §8(+330)",
                    "§7Ability Damage: §c+45% §8(+45%)",
                    "",
                    "§8This item can be reforged!",
                    "§4❣ §cRequires The Catacombs Floor VI Completion.",
                    "§5§lEPIC DUNGEON HELMET",
                    "",
                    "§7Cost",
                    "§65,000,000 Coins",
                    "§5Shadow Goggles",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(31, "MENDER_HELMET", "§9Mender Helmet", Material.GOLDEN_HELMET, 1, 80_000, -1, List.of(
                    "§7Gear Score: §d80 §8(88)",
                    "§7Health: §c+80 §8(+88)",
                    "",
                    "§7Grants §a+50✚ Mending §7while in",
                    "§7Dungeons.",
                    "",
                    "§8This item can be reforged!",
                    "§9§lRARE DUNGEON HELMET",
                    "",
                    "§7Cost",
                    "§680,000 Coins",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(32, "MENDER_FEDORA", "§5Mender Fedora", Material.GOLDEN_HELMET, 1, 800_000, -1, List.of(
                    "§7Gear Score: §d250 §8(272)",
                    "§7Health: §c+220 §8(+242)",
                    "",
                    "§7Grants §a+65✚ Mending §7and §4♥ Vitality",
                    "§7while in Dungeons.",
                    "",
                    "§8This item can be reforged!",
                    "§4❣ §cRequires The Catacombs Floor III Completion.",
                    "§5§lEPIC DUNGEON HELMET",
                    "",
                    "§7Cost",
                    "§6800,000 Coins",
                    "§9Mender Helmet",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(33, "MENDER_CROWN", "§5Mender Crown", Material.GOLDEN_HELMET, 1, 5_000_000, -1, List.of(
                    "§7Gear Score: §d300 §8(327)",
                    "§7Health: §c+270 §8(+297)",
                    "",
                    "§7Grants §a+80✚ Mending §7and §4♥ Vitality",
                    "§7while in Dungeons.",
                    "",
                    "§8This item can be reforged!",
                    "§4❣ §cRequires The Catacombs Floor VI Completion.",
                    "§5§lEPIC DUNGEON HELMET",
                    "",
                    "§7Cost",
                    "§65,000,000 Coins",
                    "§5Mender Fedora",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(34, "SUPERBOOM_TNT", "§9Superboom TNT", Material.TNT, 1, 3_000, -1, List.of(
                    "§7Blows up cracked brick walls and",
                    "§7crypts, which are typically found in ",
                    "§cDungeons §7and the §5Crystal Hollows§7.",
                    "",
                    "§9§lRARE",
                    "",
                    "§7Cost",
                    "§63,000 Coins",
                    "",
                    "§eClick to trade!"
            )),

            new ShopEntry(37, "STONE_CHESTPLATE", "§9Stone Chestplate", Material.CHAINMAIL_CHESTPLATE, 1, 80_000, -1, List.of(
                    "§7Gear Score: §d260 §8(286)",
                    "§7Defense: §a+130 §8(+143)",
                    "",
                    "§7While in Dungeons, players within §e10",
                    "§7blocks of you take §c5% §7less damage.",
                    "§7This range is extended to §e30 §7blocks",
                    "§7while playing as a Tank.",
                    "",
                    "§8This item can be reforged!",
                    "§9§lRARE DUNGEON CHESTPLATE",
                    "",
                    "§7Cost",
                    "§680,000 Coins",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(38, "METAL_CHESTPLATE", "§5Metal Chestplate", Material.IRON_CHESTPLATE, 1, 800_000, -1, List.of(
                    "§7Gear Score: §d480 §8(526)",
                    "§7Defense: §a+230 §8(+253)",
                    "",
                    "§7While in Dungeons, players within §e10",
                    "§7blocks of you take §c8% §7less damage.",
                    "§7This range is extended to §e30 §7blocks",
                    "§7while playing as a Tank.",
                    "",
                    "§8This item can be reforged!",
                    "§4❣ §cRequires The Catacombs Floor III Completion.",
                    "§5§lEPIC DUNGEON CHESTPLATE",
                    "",
                    "§7Cost",
                    "§6800,000 Coins",
                    "§9Stone Chestplate",
                    "",
                    "§eClick to trade!"
            )),
            new ShopEntry(39, "STEEL_CHESTPLATE", "§5Steel Chestplate", Material.NETHERITE_CHESTPLATE, 1, 5_000_000, -1, List.of(
                    "§7Gear Score: §d680 §8(746)",
                    "§7Defense: §a+330 §8(+363)",
                    "",
                    "§7While in Dungeons, players within §e10",
                    "§7blocks of you take §c10% §7less damage.",
                    "§7This range is extended to §e30 §7blocks",
                    "§7while playing as a Tank.",
                    "",
                    "§8This item can be reforged!",
                    "§4❣ §cRequires The Catacombs Floor VI Completion.",
                    "§5§lEPIC DUNGEON CHESTPLATE",
                    "",
                    "§7Cost",
                    "§65,000,000 Coins",
                    "§5Metal Chestplate",
                    "",
                    "§eClick to trade!"
            )),
            // Wiki cost is 500 Wither Essence; the existing shop still charges
            // the 500,000 coin price on purchase (kept for compatibility).
            new ShopEntry(40, "DUNGEONBREAKER", "§cDungeonbreaker", Material.DIAMOND_PICKAXE, 1, 500_000, -1, List.of(
                    "§7Speed: §f+20",
                    "",
                    "§6Ability: Dungeon Breaker §e§lDIG",
                    "§7While in §cThe Catacombs§7, consume §e1§c⸕",
                    "§7charge to break a block. §320§7 blocks can",
                    "§7be broken at a time, and re-appear after",
                    "§a10s§7. §e2§c⸕§7 charges are regenerated each",
                    "§7second.",
                    "",
                    "§7Charges: §e20§7/§e20§c⸕",
                    "",
                    "§c§lSPECIAL DUNGEON PICKAXE",
                    "",
                    "§7Cost",
                    "§d500 Wither Essence",
                    "",
                    "§eClick to trade!"
            ))
    );

    private static final int SELL_SLOT = 49;
    private static final int QUIVER_SLOT = 50;
    private static final int CONFIRM_SLOT = 51;

    /** Players who turned shop confirmations off (Hypixel defaults to enabled). */
    private static final Set<UUID> DISABLED_CONFIRMATIONS = new HashSet<>();

    private OpheliaShopMenu() {}

    private static String fmt(double value) {
        if (value == Math.floor(value)) return String.valueOf((int) value);
        return String.valueOf(value);
    }

    private static List<String> potionLore(int tier, long price) {
        String dur = tier == 1 ? "20:00" : "40:00";

        int regenLevel = tier <= 2 ? tier : (tier <= 5 ? 3 : 4);
        String regenAmt = fmt(tier == 1 ? 2.5 : tier == 2 ? 5 : tier <= 5 ? 7.5 : 10);

        int strengthLevel = tier <= 3 ? 3 : (tier <= 6 ? 4 : 5);
        int strengthAmt = tier <= 3 ? 20 : (tier <= 6 ? 30 : 40);

        int critLevel = tier <= 2 ? 1 : (tier <= 4 ? 2 : 3);
        int critChance = tier <= 2 ? 10 : (tier <= 4 ? 15 : 20);
        int critDamage = tier <= 2 ? 10 : (tier <= 4 ? 20 : 30);

        int speedLevel = tier == 1 ? 1 : (tier <= 5 ? 2 : 3);
        int speedAmt = tier == 1 ? 5 : (tier <= 5 ? 10 : 15);

        int resistLevel = tier <= 2 ? 1 : (tier == 3 ? 2 : (tier == 4 ? 3 : (tier <= 6 ? 4 : 5)));
        int resistAmt = tier <= 2 ? 5 : (tier == 3 ? 10 : (tier == 4 ? 15 : (tier <= 6 ? 20 : 30)));

        String rarity = tier <= 2 ? "§f§lCOMMON" : (tier <= 4 ? "§a§lUNCOMMON" : (tier <= 6 ? "§9§lRARE" : "§5§lEPIC"));

        List<String> lore = new ArrayList<>();
        lore.add("");
        lore.add("§7§4Regeneration " + ROMAN[regenLevel - 1] + " §r§f(" + dur + "§f)");
        lore.add("§r§7Grants §c+" + regenAmt + "❤ Health Regen§7.");
        lore.add("");
        lore.add("§r§4Strength " + ROMAN[strengthLevel - 1] + " §r§f(" + dur + "§f)");
        lore.add("§r§7Increases §c❁ Strength §7by");
        lore.add("§a" + strengthAmt + "§7.");
        lore.add("");
        lore.add("§r§4Critical " + ROMAN[critLevel - 1] + " §r§f(" + dur + "§f)");
        lore.add("§r§7Increases §9☣ Crit Chance §7by");
        lore.add("§a" + critChance + "% §7and §9☠ Crit Damage §7by");
        lore.add("§a" + critDamage + "%§7.");
        lore.add("");
        lore.add("§r§9Speed " + ROMAN[speedLevel - 1] + " §r§f(" + dur + "§f)");
        lore.add("§r§7Grants §a+" + speedAmt + " §f✦ Speed§7.");
        lore.add("");
        lore.add("§r§aResistance " + ROMAN[resistLevel - 1] + " §r§f(" + dur + "§f)");
        lore.add("§r§7Increases §a❈ Defense §7by");
        lore.add("§a+" + resistAmt + "§7.");
        if (tier >= 4) {
            int archeryLevel = tier == 4 ? 1 : (tier == 5 ? 2 : 3);
            String archeryAmt = tier == 4 ? "12.5" : (tier == 5 ? "25" : "50");
            lore.add("");
            lore.add("§r§bArchery " + ROMAN[archeryLevel - 1] + " §r§f(" + dur + "§f)");
            lore.add("§r§7Increases bow damage by");
            lore.add("§a" + archeryAmt + "%§7.");
        }
        lore.add("");
        lore.add("§r" + rarity);
        lore.add("");
        lore.add("§7Cost");
        lore.add("§6" + StringUtility.commaify((int) price) + " Coins");
        lore.add("");
        lore.add("§eClick to trade!");
        return lore;
    }

    public static void open(Player rawPlayer) {
        if (!(rawPlayer instanceof SkyblockPlayer player)) return;

        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Ophelia"));
        DungeonMenuItems.fill(inv);

        Map<Integer, ShopEntry> slotMap = new HashMap<>();
        for (ShopEntry entry : ENTRIES) {
            if (!isUnlocked(player, entry)) continue;
            inv.setItemStack(entry.slot(), buildDisplayStack(player, entry));
            slotMap.put(entry.slot(), entry);
        }

        inv.setItemStack(SELL_SLOT, DungeonMenuItems.stack(
                "§aSell Item", Material.HOPPER,
                "§7Click items in your inventory to sell",
                "§7them to this shop!"
        ));
        inv.setItemStack(QUIVER_SLOT, DungeonMenuItems.stack(
                "§aFill your Quiver", DungeonMenuItems.ICON_QUIVER,
                "§7Time is money! Save a few",
                "§7clicks by filling up your",
                "§7quiver.",
                "",
                "§aYour quiver is full!"
        ));
        boolean confirmEnabled = !DISABLED_CONFIRMATIONS.contains(player.getUuid());
        inv.setItemStack(CONFIRM_SLOT, DungeonMenuItems.stack(
                "§aShop Confirmations",
                confirmEnabled ? Material.LIME_DYE : Material.GRAY_DYE,
                "§7Confirm when purchasing items worth",
                "§7at least a million coins.",
                "",
                confirmEnabled ? "§eClick to disable!" : "§eClick to enable!"
        ));

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            int slot = event.getSlot();

            if (slot == SELL_SLOT) {
                player.sendMessage(text("<green>Click items in your inventory to sell them to this shop!"));
                return;
            }
            if (slot == QUIVER_SLOT) {
                player.sendMessage(text("<green>Your quiver is full!"));
                return;
            }
            if (slot == CONFIRM_SLOT) {
                if (!DISABLED_CONFIRMATIONS.remove(player.getUuid())) DISABLED_CONFIRMATIONS.add(player.getUuid());
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                open(player);
                return;
            }

            ShopEntry entry = slotMap.get(slot);
            if (entry == null) return;
            if (player.getCoins() < entry.price()) {
                player.sendMessage(text("<red>You don't have enough coins for " + entry.display() + "<red>!"));
                player.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 1f, 1f));
                return;
            }

            ItemStack stack = buildPurchasedStack(player, entry);
            if (stack == null) {
                player.sendMessage(text("<red>That item is unavailable right now."));
                return;
            }
            if (!player.getInventory().addItemStack(stack)) {
                player.sendMessage(text("<red>Your inventory is full!"));
                return;
            }
            player.removeCoins(entry.price());
            player.sendMessage(text("<green>Purchased " + entry.display() + " <gray>for <gold>"
                    + StringUtility.commaify((int) entry.price()) + " Coins<gray>!"));
            player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 1f, 1.3f));
            open(player);
        });

        player.openInventory(inv);
    }

    /**
     * Hypixel unlocks Ophelia stock progressively with Catacombs floor
     * completions (F1 -> Dungeon II, F2 -> III, F3 -> IV + Hyper Cleaver/...,
     * F4 -> V, F5 -> VI, F6 -> VII + Giant Cleaver/...). The local player
     * profile does not track Catacombs completions yet, so everything stays
     * available; hook the completion lookup here once it exists.
     */
    private static boolean isUnlocked(SkyblockPlayer player, ShopEntry entry) {
        return true;
    }

    private static final PotionType WATER_POTION = PotionType.fromKey("minecraft:water");

    /** Only show the wiki tooltip for potions, not the vanilla potion effect lines. */
    private static final TooltipDisplay POTION_TOOLTIP_DISPLAY = new TooltipDisplay(false, java.util.Set.of(
            POTION_CONTENTS, ATTRIBUTE_MODIFIERS, UNBREAKABLE));

    private static PotionContents potionContents(int rgb) {
        Color color = new Color((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
        return new PotionContents(WATER_POTION, color);
    }

    private static ItemStack buildDisplayStack(SkyblockPlayer player, ShopEntry entry) {
        Component name = DungeonMenuItems.msg(entry.display());
        List<Component> lore = DungeonMenuItems.lore(entry.lore());

        if (entry.potionColor() >= 0) {
            return ItemStackCreator.getStack(name, Material.POTION, entry.amount(), lore)
                    .set(POTION_CONTENTS, potionContents(entry.potionColor()))
                    .set(TOOLTIP_DISPLAY, POTION_TOOLTIP_DISPLAY)
                    .build();
        }

        SkyblockItem registered = ItemRegistry.getItem(entry.itemId());
        if (registered != null && registered.getMaterial() != null
                && entry.itemId().equalsIgnoreCase(registered.getItemId())) {
            ItemStack base = registered.buildItemStack(player);
            ItemStack.Builder builder = ItemStackCreator.getFromStack(base).amount(entry.amount());
            builder.set(CUSTOM_NAME, name);
            builder.set(LORE, lore);
            return builder.build();
        }

        ItemStack.Builder fallback = ItemStackCreator.getStack(name, entry.material(), entry.amount(), lore);
        if ("DUNGEONBREAKER".equalsIgnoreCase(entry.itemId())) {
            fallback = ItemStackCreator.enchant(fallback);
        }
        return fallback.build();
    }

    private static ItemStack buildPurchasedStack(SkyblockPlayer player, ShopEntry entry) {
        SkyblockItem item = ItemRegistry.getItem(entry.itemId());
        if (item != null && item.getMaterial() != null && entry.itemId().equalsIgnoreCase(item.getItemId())) {
            ItemStack stack = item.buildItemStack(player);
            return entry.amount() > 1 ? stack.withAmount(entry.amount()) : stack;
        }
        List<String> description = new ArrayList<>();
        for (String line : entry.lore()) {
            if ("§7Cost".equals(line)) break;
            description.add(line);
        }
        while (!description.isEmpty() && description.get(description.size() - 1).isEmpty()) {
            description.remove(description.size() - 1);
        }
        ItemStack.Builder builder = ItemStackCreator.getStack(
                DungeonMenuItems.msg(entry.display()), entry.material(), entry.amount(), DungeonMenuItems.lore(description));
        if (entry.potionColor() >= 0) {
            builder.set(POTION_CONTENTS, potionContents(entry.potionColor()));
            builder.set(TOOLTIP_DISPLAY, POTION_TOOLTIP_DISPLAY);
        }
        return builder.build();
    }
}
