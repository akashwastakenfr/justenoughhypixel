package fun.ascent.skyblock.dungeon.gui;

import fun.ascent.common.redis.RedisManager;
import fun.ascent.common.util.ProxyTransfer;
import fun.ascent.skyblock.dungeon.DungeonFloors;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.profiles.ProfileManager;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static fun.ascent.common.StringUtility.text;

/**
 * Mort's "Catacombs Gate" menu, matching the current Hypixel floor selector
 * (normal floors, Master Mode page, Dungeon Classes, Catacombs Profile,
 * Dungeon Rules and Tips and the Party Finder entry screen).
 */
public final class DungeonFloorMenu {

    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};

    /** Index = floor number (0 = Entrance). */
    private static final String[] SIZES = {
            "Tiny", "Tiny", "Small", "Small", "Small", "Medium", "Medium", "Large"
    };

    private static final String[] REQUIREMENTS = {
            "§bCombat Level XV",
            "§dCatacombs Level I",
            "§dCatacombs Level III",
            "§dCatacombs Level V",
            "§dCatacombs Level IX",
            "§dCatacombs Level XIV",
            "§dCatacombs Level XIX",
            "§dCatacombs Level XXIV"
    };

    private static final String[] MASTER_REQUIREMENTS = {
            null,
            "§dCatacombs Level XXV",
            "§dCatacombs Level XXVI",
            "§dCatacombs Level XXVIII",
            "§dCatacombs Level XXX",
            "§dCatacombs Level XXXII",
            "§dCatacombs Level XXXIV",
            "§dCatacombs Level XXXVI"
    };

    /** Subtitle + three description lines, indexed by floor number. */
    private static final String[][] FLOOR_LORE = {
            {
                    "§8Stalker",
                    "§7This strange creature is roaming the",
                    "§7Catacombs to add powerful adventurers to",
                    "§7its collection."
            },
            {
                    "§8New Necromancer",
                    "§7Involved in the dark arts due to his",
                    "§7parents' insistence. Originally worked as",
                    "§7a Circus clown."
            },
            {
                    "§8Apprentice Necromancer",
                    "§7First of his class. His teacher said he",
                    "§7will do \"great things\"."
            },
            {
                    "§8Professor",
                    "§7Despite his great technique, he failed",
                    "§7the Masters exam three times. Works from 8",
                    "§7to 5. Cares about his students."
            },
            {
                    "§8Shaman Necromancer",
                    "§7Powerful Necromancer that specializes in",
                    "§7animals. Calls himself a vegetarian, go",
                    "§7figure."
            },
            {
                    "§8Master Necromancer",
                    "§7Strongly believes he will become the",
                    "§7Lord one day. Subject of mockeries, even",
                    "§7from his disciples."
            },
            {
                    "§8Necromancer Lord",
                    "§7Necromancy was always strong in his",
                    "§7family. Says he once beat a Wither in a",
                    "§7duel. Likes to brag."
            },
            {
                    "§8The Wither Lords",
                    "§7Disciples of the Wither King. Inherited",
                    "§7the Catacombs eons ago. Never defeated,",
                    "§7feared by anything living AND dead."
            }
    };

    private static final String[] CLASS_IDS = {"Healer", "Mage", "Berserk", "Archer", "Tank"};
    private static final int[] CLASS_SLOTS = {11, 12, 13, 14, 15};
    private static final Material[] CLASS_ICONS = {
            DungeonMenuItems.ICON_CLASS_HEALER, DungeonMenuItems.ICON_CLASS_MAGE,
            DungeonMenuItems.ICON_CLASS_BERSERK, DungeonMenuItems.ICON_CLASS_ARCHER,
            DungeonMenuItems.ICON_CLASS_TANK
    };

    private static final List<String> CLASS_SHARED_FOOTER = List.of(
            "",
            "§aAll positive bonus stats are doubled if",
            "§aonly 1 player uses this class in a dungeon.",
            "",
            "§eClick to select!"
    );

    private static final List<String> HEALER_LORE = buildClassLore(List.of(),
            List.of("Renew", "Healing Aura", "Revive", "Orbies", "Soul Tether", "Overheal"),
            List.of("Healing Circle", "Wish"),
            List.of("Healing Potion", "Revive Self"));
    private static final List<String> MAGE_LORE = buildClassLore(
            List.of("§7Intelligence: §a+250", ""),
            List.of("Mage Staff", "Efficient Spells"),
            List.of("Guided Sheep", "Thunderstorm"),
            List.of("Pop-up Wall", "Fireball"));
    private static final List<String> BERSERK_LORE = buildClassLore(
            List.of("§7Melee Damage: §c+§c30%", "", "§7Walk Speed: §a+30", ""),
            List.of("Bloodlust", "Lust for Blood", "Indomitable", "Weapon Master"),
            List.of("Throwing Axe", "Ragnarok"),
            List.of("Strength Potion", "Ghost Axe"));
    private static final List<String> ARCHER_LORE = buildClassLore(
            List.of("§7Arrow Damage: §c+§c120%", "§7Melee Damage: §c-§c25%", ""),
            List.of("Doubleshot", "Bone Plating", "Bouncy Arrows"),
            List.of("Explosive Shot", "Machine Gun Bow"),
            List.of("Stun Bow", "Healing Bow"));
    private static final List<String> TANK_LORE = buildClassLore(
            List.of("§7Health: §a+100", "§7Defense: §a+50", ""),
            List.of("Protective Barrier", "Taunt", "Diversion", "Defensive Stance"),
            List.of("Seismic Wave", "Castle of Stone"),
            List.of("Stun Potion", "Absorption Potion"));

    private static final List<List<String>> CLASS_LORES = List.of(
            HEALER_LORE, MAGE_LORE, BERSERK_LORE, ARCHER_LORE, TANK_LORE
    );

    private static final List<String> RULES_GENERAL_LORE = List.of(
            "§8∙ §7Cannot warp to private island while in",
            "§7Dungeons.",
            "§8∙ §7Horses and other mounts cannot be",
            "§7spawned.",
            "§8∙ §7Shops inside Dungeons take directly",
            "§7from your §cbank§7. You do not have a",
            "§7Coin Purse.",
            "§8∙ §7Your §aDrop §7key triggers your §aUltimate",
            "§7Class Ability§7.",
            "§8∙ §7Your §aDrop Stack §7keys trigger your",
            "§7normal §aClass Ability§7.",
            "§8∙ §7You gain §b5 §7+ §b1% §7of your maximum",
            "§7mana back every time you hit an",
            "§7enemy with a sword or bow."
    );
    private static final List<String> RULES_COMBAT_LORE = List.of(
            "§8∙ §7Any §f✦ Speed §7above §a100 §f✦ Speed §7is",
            "§7nerfed by §e33.3%§7.",
            "§8∙ §7Arrows deal reduced knockback.",
            "§8∙ §7Damage against bosses is reduced",
            "§7above certain thresholds."
    );
    private static final List<String> RULES_ENCHANT_LORE = List.of(
            "§8∙ §7§aDragon Tracer §7Enchantment is",
            "§7disabled.",
            "§8∙ §7§aAuto-pickup perk is disabled.",
            "§8∙ §7Healing from the §aVampirism",
            "§7§a§7Enchantment is nerfed §e10x§7.",
            "§8∙ §7The Venomous §7Enchantment's",
            "§7slowness effect is heavily nerfed."
    );
    private static final List<String> RULES_DEATH_LORE = List.of(
            "§8∙ §7Dying turns you into a §aGhost§7,",
            "§7granting special abilities. Ghosts can",
            "§7be revived during the course of a",
            "§7Dungeon.",
            "§8∙ §7If you leave during a Dungeon run,",
            "§7you can still return as a Ghost and",
            "§7be revived."
    );
    private static final List<String> RULES_TIPS_LORE = List.of(
            "§8∙ §7Try to use all §a5 Classes §7in your",
            "§7party to gain §aClass bonuses§7!",
            "§8∙ §7When opening doors, players playing",
            "§7as §aTanks §7should go first. Opening",
            "§7doors is dangerous!",
            "§8∙ §7Monsters with §e⟪ ⟫ §7next to their",
            "§7name should be killed as soon as",
            "§7possible!",
            "§8∙ §7Dungeons are §e§ofilled §7with secrets.",
            "§7Keep your eyes peeled!",
            "§8∙ §7Even if you die and become a Ghost,",
            "§7use your §aGhost Abilities §7to help your",
            "§7team until you are revived!",
            "§8∙ §7Always keep your §6Dungeon Orb §7in",
            "§7your hotbar! It magically adjusts to",
            "§7fit your Dungeon class, allowing you",
            "§7to activate class-specific abilities!",
            "§8∙ §7§9Superboom TNT §7can be used to blow",
            "§7up cracked walls and crypts!"
    );

    // Shared with skyblock.dungeon's DungeonReadyMenu through JVM system
    // properties (core-skyblock cannot depend on the skyblock.dungeon module).
    private static final String READY_CLASS_KEY_PREFIX = "ascent.dungeon.selected_class.";
    private static final String READY_AUTO_KEY_PREFIX = "ascent.dungeon.auto_ready.";

    private DungeonFloorMenu() {}

    /** Selected dungeon class shared with DungeonReadyMenu, or "None". */
    private static String selectedClass(SkyblockPlayer player) {
        String value = System.getProperty(READY_CLASS_KEY_PREFIX + player.getUuid());
        return value == null || value.isBlank() ? "None" : value;
    }

    private static void setSelectedClass(SkyblockPlayer player, String className) {
        System.setProperty(READY_CLASS_KEY_PREFIX + player.getUuid(), className);
    }

    private static boolean isAutoReady(SkyblockPlayer player) {
        return "true".equals(System.getProperty(READY_AUTO_KEY_PREFIX + player.getUuid()));
    }

    private static void setAutoReady(SkyblockPlayer player, boolean autoReady) {
        if (autoReady) {
            System.setProperty(READY_AUTO_KEY_PREFIX + player.getUuid(), "true");
        } else {
            System.clearProperty(READY_AUTO_KEY_PREFIX + player.getUuid());
        }
    }

    private static List<String> buildClassLore(List<String> stats, List<String> passives,
                                                List<String> orbAbilities, List<String> ghostAbilities) {
        List<String> lore = new ArrayList<>(stats);
        lore.add("§f§lClass Passives§r");
        for (String passive : passives) lore.add("§8∙ §a" + passive);
        lore.add("");
        lore.add("§f§lDungeon Orb Abilities§r");
        for (String ability : orbAbilities) lore.add("§8∙ §6" + ability);
        lore.add("");
        lore.add("§f§lGhost Abilities§r");
        for (String ability : ghostAbilities) lore.add("§8∙ §f" + ability);
        lore.addAll(CLASS_SHARED_FOOTER);
        return lore;
    }

    public static void open(Player rawPlayer) {
        open(rawPlayer, false);
    }

    public static void open(Player rawPlayer, boolean masterMode) {
        if (!(rawPlayer instanceof SkyblockPlayer player)) return;

        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Catacombs Gate"));
        DungeonMenuItems.fill(inv);

        Map<Integer, String> slotToFloor = new HashMap<>();

        if (!masterMode) {
            addFloor(inv, slotToFloor, 11, "E", false);
            addFloor(inv, slotToFloor, 12, "F1", false);
            addFloor(inv, slotToFloor, 13, "F2", false);
            addFloor(inv, slotToFloor, 14, "F3", false);
            addFloor(inv, slotToFloor, 15, "F4", false);
            addFloor(inv, slotToFloor, 21, "F5", false);
            addFloor(inv, slotToFloor, 22, "F6", false);
            addFloor(inv, slotToFloor, 23, "F7", false);
        } else {
            addFloor(inv, slotToFloor, 12, "M1", true);
            addFloor(inv, slotToFloor, 13, "M2", true);
            addFloor(inv, slotToFloor, 14, "M3", true);
            addFloor(inv, slotToFloor, 15, "M4", true);
            addFloor(inv, slotToFloor, 21, "M5", true);
            addFloor(inv, slotToFloor, 22, "M6", true);
            addFloor(inv, slotToFloor, 23, "M7", true);
        }

        inv.setItemStack(40, DungeonMenuItems.stack(
                masterMode ? "§aMaster Mode" : "§cMaster Mode",
                DungeonMenuItems.ICON_REDSTONE_KEY,
                "§8§oLike normal Dungeons... but",
                "§8§omore hardcore.",
                "",
                "§eClick to toggle!"
        ));

        inv.setItemStack(45, DungeonMenuItems.stack(
                "§aDungeon Classes", Material.NETHER_STAR,
                "§7View and select a dungeon class.",
                "",
                "§aCurrently Selected: §b" + selectedClass(player),
                "",
                "§eClick to open!"
        ));
        inv.setItemStack(48, DungeonMenuItems.stack(
                "§aFind a Party", Material.REDSTONE_BLOCK,
                "§7Use the Party Finder to join a",
                "§7party queued for the dungeon.",
                "",
                "§eClick to browse!"
        ));
        inv.setItemStack(49, DungeonMenuItems.closeButton());
        boolean auto = isAutoReady(player);
        inv.setItemStack(50, DungeonMenuItems.stack(
                "§aToggle Auto Ready Up",
                auto ? Material.LIME_STAINED_GLASS : Material.RED_STAINED_GLASS,
                "§7Auto ready up when joining §aThe",
                "§aCatacombs §7if you have the",
                "§7requirements, so you don't have",
                "§7to!",
                "",
                auto ? "§7Currently: §aEnabled!" : "§7Currently: §cDisabled!",
                "",
                "§eClick to toggle!"
        ));
        inv.setItemStack(52, DungeonMenuItems.stack(
                "§aCatacombs Profile", Material.OAK_SIGN,
                "§7View your statistics, best",
                "§7performances, and more for §cThe",
                "§cCatacombs§7!",
                "",
                "§eClick to view!"
        ));
        inv.setItemStack(53, DungeonMenuItems.stack(
                "§aDungeon Rules and Tips", Material.REDSTONE_TORCH,
                "§7SkyBlock Dungeons has special",
                "§7rules! Some things inside",
                "§7Dungeons work differently than",
                "§7they do in regular SkyBlock.",
                "§7This menu describes the list of",
                "§7changes!",
                "",
                "§eClick to view!"
        ));

        final boolean currentMaster = masterMode;
        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            int slot = event.getSlot();

            if (slot == 40) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1.2f));
                open(player, !currentMaster);
                return;
            }
            if (slot == 49) {
                player.closeInventory();
                return;
            }
            if (slot == 45) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                openClassesMenu(player, currentMaster);
                return;
            }
            if (slot == 48) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                openPartyFinderMenu(player, currentMaster);
                return;
            }
            if (slot == 50) {
                setAutoReady(player, !isAutoReady(player));
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                open(player, currentMaster);
                return;
            }
            if (slot == 52) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                openProfileMenu(player, currentMaster);
                return;
            }
            if (slot == 53) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                openRulesMenu(player, currentMaster);
                return;
            }

            String floor = slotToFloor.get(slot);
            if (floor == null) return;
            queueFloor(player, floor);
        });

        player.openInventory(inv);
    }

    /** Wiki-matching 4-row "Dungeon Classes" menu (classes 11-15, Go Back 30, Close 31). */
    private static void openClassesMenu(SkyblockPlayer player, boolean masterMode) {
        Inventory inv = new Inventory(InventoryType.CHEST_4_ROW, Component.text("Dungeon Classes"));
        DungeonMenuItems.fill(inv);

        for (int i = 0; i < CLASS_IDS.length; i++) {
            inv.setItemStack(CLASS_SLOTS[i], DungeonMenuItems.stack(
                    "§7[Lvl 0] §a" + CLASS_IDS[i], CLASS_ICONS[i], CLASS_LORES.get(i)));
        }
        inv.setItemStack(30, DungeonMenuItems.goBack("Catacombs Gate"));
        inv.setItemStack(31, DungeonMenuItems.closeButton());

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            int slot = event.getSlot();
            if (slot == 30) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                open(player, masterMode);
                return;
            }
            if (slot == 31) {
                player.closeInventory();
                return;
            }
            for (int i = 0; i < CLASS_SLOTS.length; i++) {
                if (CLASS_SLOTS[i] == slot) {
                    setSelectedClass(player, CLASS_IDS[i]);
                    player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1.2f));
                    player.sendMessage(text("<green>Selected dungeon class: <aqua>" + CLASS_IDS[i]));
                    open(player, masterMode);
                    return;
                }
            }
        });
        player.openInventory(inv);
    }

    /** Wiki-matching "Catacombs Profile" menu (floor stats locked until played). */
    private static void openProfileMenu(SkyblockPlayer player, boolean masterMode) {
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Catacombs Profile"));
        DungeonMenuItems.fill(inv);

        int[] slots = {11, 12, 13, 14, 15, 21, 22, 23};
        for (int n = 0; n <= 7; n++) {
            String title = n == 0
                    ? "§cThe Catacombs §8- §eEntrance"
                    : "§cThe Catacombs §8- §eFloor " + ROMAN[n - 1];
            inv.setItemStack(slots[n], DungeonMenuItems.stack(
                    title, floorIcon(n == 0 ? "E" : "F" + n, false),
                    "",
                    "§7Play this floor once to unlock",
                    "§7stats for it!",
                    "",
                    "§cLOCKED"
            ));
        }
        inv.setItemStack(48, DungeonMenuItems.goBack("Catacombs Gate"));
        inv.setItemStack(49, DungeonMenuItems.closeButton());

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            if (event.getSlot() == 48) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                open(player, masterMode);
            } else if (event.getSlot() == 49) {
                player.closeInventory();
            }
        });
        player.openInventory(inv);
    }

    /** Wiki-matching "Dungeon Rules and Tips" menu. */
    private static void openRulesMenu(SkyblockPlayer player, boolean masterMode) {
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Dungeon Rules and Tips"));
        DungeonMenuItems.fill(inv);

        inv.setItemStack(20, DungeonMenuItems.stack(
                "§aGeneral Changes", Material.COMMAND_BLOCK, RULES_GENERAL_LORE));
        inv.setItemStack(21, DungeonMenuItems.stack(
                "§aCombat Changes", Material.DIAMOND_SWORD, RULES_COMBAT_LORE));
        inv.setItemStack(22, DungeonMenuItems.stack(
                "§aEnchantment Changes", Material.ENCHANTING_TABLE, RULES_ENCHANT_LORE));
        inv.setItemStack(23, DungeonMenuItems.stack(
                "§aDeath Rules", DungeonMenuItems.ICON_RULES_GHOST, RULES_DEATH_LORE));
        inv.setItemStack(24, DungeonMenuItems.stack(
                "§aTips", Material.OAK_SIGN, RULES_TIPS_LORE));
        inv.setItemStack(48, DungeonMenuItems.goBack("Catacombs Gate"));
        inv.setItemStack(49, DungeonMenuItems.closeButton());

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            if (event.getSlot() == 48) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                open(player, masterMode);
            } else if (event.getSlot() == 49) {
                player.closeInventory();
            }
        });
        player.openInventory(inv);
    }

    /** Wiki-matching "Party Finder" entry screen. */
    private static void openPartyFinderMenu(SkyblockPlayer player, boolean masterMode) {
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Party Finder"));
        DungeonMenuItems.fill(inv);

        inv.setItemStack(45, DungeonMenuItems.stack(
                "§aStart a new queue", Material.REDSTONE_BLOCK,
                "§7Queue up with other players to",
                "§7defeat a Dungeon.",
                "",
                "§eClick to queue!"
        ));
        inv.setItemStack(46, DungeonMenuItems.stack(
                "§aRefresh", Material.EMERALD_BLOCK,
                "§7Refresh the list of active",
                "§7groups matching your search.",
                "",
                "§eClick to refresh!"
        ));
        inv.setItemStack(48, DungeonMenuItems.goBack("Catacombs Gate"));
        inv.setItemStack(49, DungeonMenuItems.closeButton());
        inv.setItemStack(50, DungeonMenuItems.stack(
                "§aSearch Settings", Material.NETHER_STAR,
                "§7Change your search settings to",
                "§7find groups suited to you!",
                "",
                "§aDungeon: §bAny",
                "§aFloor: §bAny",
                "§aSearch text: §fNone!",
                "§aClass Level: §f0-50",
                "§aDungeon Level: §f0-50",
                "",
                "§eClick to open!"
        ));

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            switch (event.getSlot()) {
                case 45 -> {
                    player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                    player.sendMessage(text("<green>Party Finder <gray>- no public parties are queued right now."));
                    player.sendMessage(text("<gray>Queue for a floor directly or invite friends to your party."));
                }
                case 46 -> {
                    player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                    player.sendMessage(text("<gray>No active groups match your search."));
                }
                case 48 -> {
                    player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                    open(player, masterMode);
                }
                case 49 -> player.closeInventory();
                case 50 -> {
                    player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                    openSearchSettingsMenu(player, masterMode);
                }
                default -> {}
            }
        });
        player.openInventory(inv);
    }

    /** Wiki-matching 4-row "Search Settings" menu (Party Finder). */
    private static void openSearchSettingsMenu(SkyblockPlayer player, boolean masterMode) {
        Inventory inv = new Inventory(InventoryType.CHEST_4_ROW, Component.text("Search Settings"));
        DungeonMenuItems.fill(inv);

        inv.setItemStack(10, DungeonMenuItems.stack(
                "§aSelect Floor", Material.GRASS_BLOCK,
                "§7Allows you to change your",
                "§7selected floor number.",
                "",
                "§aCurrently Selected: §bAny",
                "",
                "§eClick to change!"
        ));
        inv.setItemStack(11, DungeonMenuItems.stack(
                "§aSelect Dungeon Type", Material.ORANGE_STAINED_GLASS_PANE,
                "§7Allows you to change your",
                "§7selected dungeon type.",
                "",
                "§aCurrently Selected: §bAny",
                "",
                "§eClick to change!"
        ));
        inv.setItemStack(12, DungeonMenuItems.stack(
                "§aSelect Class Level", Material.BLAZE_ROD,
                "§7Allows you to search for groups",
                "§7between the specified class",
                "§7level range.",
                "",
                "§aCurrently Selected: §b0-50",
                "",
                "§eClick to change!"
        ));
        inv.setItemStack(14, DungeonMenuItems.stack(
                "§aSelect Dungeon Level", Material.DIAMOND_SWORD,
                "§7Allows you to search for groups",
                "§7between the specified dungeon",
                "§7level range.",
                "",
                "§aCurrently Selected: §b0-50",
                "",
                "§eClick to change!"
        ));
        inv.setItemStack(15, DungeonMenuItems.stack(
                "§aEnter Search", Material.OAK_SIGN,
                "§7Allows you search for groups",
                "§7that contain certain keywords.",
                "",
                "§aCurrent search: §fNone!",
                "",
                "§eClick to change!"
        ));
        inv.setItemStack(16, DungeonMenuItems.stack(
                "§aSort Groups", Material.PAPER,
                "§7Change the order of groups in",
                "§7the menu.",
                "",
                "§aCurrently Selected: §bRecently Created",
                "",
                "§eClick to change!"
        ));
        inv.setItemStack(30, DungeonMenuItems.goBack("Party Finder"));
        inv.setItemStack(31, DungeonMenuItems.closeButton());

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (event.getPlayer() != player) return;
            event.setCancelled(true);
            if (event.getSlot() == 30) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                openPartyFinderMenu(player, masterMode);
            } else if (event.getSlot() == 31) {
                player.closeInventory();
            } else if (event.getSlot() == 10 || event.getSlot() == 11 || event.getSlot() == 12
                    || event.getSlot() == 14 || event.getSlot() == 15 || event.getSlot() == 16) {
                player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
                player.sendMessage(text("<gray>Search settings are fixed to <aqua>Any <gray>while no public parties are queued."));
            }
        });
        player.openInventory(inv);
    }

    private static Material floorIcon(String floor, boolean master) {
        if (floor.equals("E")) return DungeonMenuItems.ICON_ENTRANCE_FLOOR;
        if (master) return DungeonMenuItems.ICON_MASTER_FLOOR;
        return DungeonMenuItems.ICON_NORMAL_FLOOR;
    }

    private static void addFloor(Inventory inv, Map<Integer, String> slotToFloor, int slot, String floor, boolean master) {
        int n = DungeonFloors.floorNumber(floor);
        boolean entrance = floor.equals("E");
        String roman = (n >= 1 && n <= 7) ? ROMAN[n - 1] : "";

        String title;
        if (master) {
            title = "§a§lMASTER MODE§r§a Catacombs §8- §eFloor " + roman;
        } else if (entrance) {
            title = "§aThe Catacombs §8- §eEntrance";
        } else {
            title = "§aThe Catacombs §8- §eFloor " + roman;
        }

        List<String> lore = new ArrayList<>();
        lore.add("§7Dungeon Size: §b" + SIZES[n]);
        lore.add("§7Party size: §92-5");
        lore.add("");
        if (entrance) {
            lore.add("§7Mini-Boss: §cThe Watcher§a ✔");
        } else {
            String boss = DungeonFloors.bossName(floor);
            lore.add("§7Boss: §c" + (master ? "§lMASTER §r§c" : "") + boss + "§a ✔");
        }
        for (String line : FLOOR_LORE[n]) lore.add(line);
        lore.add("");
        String requirement = master ? MASTER_REQUIREMENTS[n] : REQUIREMENTS[n];
        lore.add("§7Requires: " + requirement);
        lore.add("");
        lore.add("§eClick to queue for dungeon!");

        inv.setItemStack(slot, DungeonMenuItems.stack(title, floorIcon(floor, master), lore));
        slotToFloor.put(slot, floor);
    }

    private static void queueFloor(SkyblockPlayer player, String floor) {
        String server = DungeonFloors.findDungeonServer();
        if (server == null) {
            player.sendMessage(text("<red>Dungeon server is currently offline!"));
            player.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 1f, 1f));
            return;
        }
        try {
            RedisManager.get().setPendingDungeonFloor(player.getUuid().toString(), floor);
        } catch (Exception e) {
            player.sendMessage(text("<red>Dungeon queue is unavailable right now."));
            return;
        }
        if (player.getActiveProfile() != null) {
            try {
                ProfileManager.saveProfile(player.getActiveProfile().profileID);
            } catch (Exception ignored) {}
        }
        player.closeInventory();
        player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1.2f));
        player.sendMessage(text("<green>Entering <red>" + DungeonFloors.displayName(floor) + "<green>..."));
        ProxyTransfer.send(player, server);
    }
}
