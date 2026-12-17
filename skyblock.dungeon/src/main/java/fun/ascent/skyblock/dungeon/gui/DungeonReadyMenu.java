package fun.ascent.skyblock.dungeon.gui;

import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.dungeon.DungeonInstance;
import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.item.items.misc.DungeonOrb;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static fun.ascent.common.StringUtility.text;

/**
 * Mort's "Ready Up" menu in the Catacombs starting room.
 *
 * <p>Right-clicking starter-room Mort opens this 6-row menu: the five dungeon
 * classes sit at slots 11-15 (selected class is highlighted, clicking the
 * already-selected class toggles ready), party members are shown as player
 * heads at 29-33 with their ready state as stained glass directly below at
 * 38-42 (red = not ready, green = ready; only your own glass toggles ready),
 * Toggle Auto Ready Up is at 50 and Close is at 49. The run starts once every
 * online party member is ready (handled by {@link DungeonInstance}).</p>
 */
public final class DungeonReadyMenu {

    private static final int[] CLASS_SLOTS = {11, 12, 13, 14, 15};
    private static final String[] CLASS_IDS = {"Healer", "Mage", "Berserk", "Archer", "Tank"};
    private static final Material[] CLASS_ICONS = {
            Material.SPLASH_POTION, Material.BLAZE_ROD, Material.IRON_SWORD, Material.BOW, Material.LEATHER_CHESTPLATE
    };
    private static final int[] MEMBER_HEAD_SLOTS = {29, 30, 31, 32, 33};
    private static final int[] MEMBER_GLASS_SLOTS = {38, 39, 40, 41, 42};
    private static final int CLOSE_SLOT = 49;
    private static final int AUTO_READY_SLOT = 50;

    /**
     * Shared preference keys. Stored in JVM system properties so this class and
     * core-skyblock's {@code DungeonFloorMenu} (which cannot depend on the
     * skyblock.dungeon module) read and write the exact same dungeon class and
     * auto-ready state without duplicating maps.
     */
    public static final String CLASS_KEY_PREFIX = "ascent.dungeon.selected_class.";
    public static final String AUTO_READY_KEY_PREFIX = "ascent.dungeon.auto_ready.";

    private DungeonReadyMenu() {}

    /** Selected dungeon class for the player, or {@code null} if none was chosen. */
    public static String getSelectedClass(UUID uuid) {
        if (uuid == null) return null;
        String value = System.getProperty(CLASS_KEY_PREFIX + uuid);
        return value == null || value.isBlank() ? null : value;
    }

    public static void setSelectedClass(UUID uuid, String className) {
        if (uuid == null) return;
        if (className == null || className.isBlank()) {
            System.clearProperty(CLASS_KEY_PREFIX + uuid);
        } else {
            System.setProperty(CLASS_KEY_PREFIX + uuid, className);
        }
    }

    public static boolean isAutoReady(UUID uuid) {
        return uuid != null && "true".equals(System.getProperty(AUTO_READY_KEY_PREFIX + uuid));
    }

    public static void setAutoReady(UUID uuid, boolean autoReady) {
        if (uuid == null) return;
        if (autoReady) {
            System.setProperty(AUTO_READY_KEY_PREFIX + uuid, "true");
        } else {
            System.clearProperty(AUTO_READY_KEY_PREFIX + uuid);
        }
    }

    /** Clears dungeon menu preferences for a player; call on disconnect. */
    public static void clear(UUID uuid) {
        if (uuid == null) return;
        System.clearProperty(CLASS_KEY_PREFIX + uuid);
        System.clearProperty(AUTO_READY_KEY_PREFIX + uuid);
    }

    /**
     * Called when a player right-clicks starter-room Mort. Kept under the
     * historical {@code open} name so DungeonMortStartNPC/DungeonInstance
     * callers do not change.
     */
    public static void open(SkyblockPlayer player, DungeonInstance dungeon) {
        if (player == null || dungeon == null) return;
        if (dungeon.isCompleted() || dungeon.isRunStarted()) return;

        giveDungeonOrbIfMissing(player);

        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, Component.text("Ready Up"));
        render(inv, player, dungeon);

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (!(event.getPlayer() instanceof SkyblockPlayer clicker) || clicker != player) return;
            event.setCancelled(true);
            if (dungeon.isCompleted() || dungeon.isRunStarted()) {
                clicker.closeInventory();
                return;
            }
            int slot = event.getSlot();

            if (slot == CLOSE_SLOT) {
                clicker.closeInventory();
                return;
            }
            if (slot == AUTO_READY_SLOT) {
                setAutoReady(clicker.getUuid(), !isAutoReady(clicker.getUuid()));
                playClick(clicker);
                render(inv, clicker, dungeon);
                return;
            }

            for (int i = 0; i < CLASS_SLOTS.length; i++) {
                if (slot != CLASS_SLOTS[i]) continue;
                String current = getSelectedClass(clicker.getUuid());
                if (CLASS_IDS[i].equals(current)) {
                    // Clicking the already-selected class readies/un-readies directly.
                    dungeon.toggleReady(clicker);
                } else {
                    setSelectedClass(clicker.getUuid(), CLASS_IDS[i]);
                }
                playClick(clicker);
                render(inv, clicker, dungeon);
                return;
            }

            for (int i = 0; i < MEMBER_GLASS_SLOTS.length; i++) {
                if (slot != MEMBER_GLASS_SLOTS[i]) continue;
                List<SkyblockPlayer> ordered = orderedMembers(dungeon, clicker);
                if (i < ordered.size() && ordered.get(i).getUuid().equals(clicker.getUuid())) {
                    dungeon.toggleReady(clicker);
                    playClick(clicker);
                    render(inv, clicker, dungeon);
                }
                return;
            }
        });

        player.openInventory(inv);
    }

    private static void playClick(SkyblockPlayer player) {
        player.playSound(Sound.sound(Key.key("ui.button.click"), Sound.Source.PLAYER, 1f, 1f));
    }

    /** Party members ordered with the viewer in the centre slot (index 2), max 5. */
    private static List<SkyblockPlayer> orderedMembers(DungeonInstance dungeon, SkyblockPlayer viewer) {
        List<SkyblockPlayer> others = new ArrayList<>();
        boolean selfIncluded = false;
        for (SkyblockPlayer member : dungeon.members().values()) {
            if (member.getUuid().equals(viewer.getUuid())) {
                selfIncluded = true;
            } else {
                others.add(member);
            }
        }
        List<SkyblockPlayer> ordered = new ArrayList<>(others);
        if (selfIncluded) {
            int index = Math.min(2, ordered.size());
            ordered.add(index, viewer);
        }
        return ordered.size() > MEMBER_HEAD_SLOTS.length ? ordered.subList(0, MEMBER_HEAD_SLOTS.length) : ordered;
    }

    private static void render(Inventory inv, SkyblockPlayer viewer, DungeonInstance dungeon) {
        ItemStack filler = ItemStack.builder(Material.BLACK_STAINED_GLASS_PANE)
                .customName(Component.space()).build();
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, filler);

        // Classes at 11-15; selected one is highlighted and can be clicked again to ready.
        String selected = getSelectedClass(viewer.getUuid());
        for (int i = 0; i < CLASS_SLOTS.length; i++) {
            boolean isSelected = CLASS_IDS[i].equals(selected);
            List<String> lore = new ArrayList<>();
            lore.add(isSelected ? "<green>Currently Selected!" : "<gray>Click to select!");
            if (isSelected) lore.add("<yellow>Click to ready up!");
            ItemStack.Builder builder = ItemStackCreator.getStack(
                    (isSelected ? "<green><bold>" : "<green>") + CLASS_IDS[i],
                    CLASS_ICONS[i], 1, lore);
            if (isSelected) builder = ItemStackCreator.enchant(builder);
            inv.setItemStack(CLASS_SLOTS[i], builder.build());
        }

        // Party member heads at 29-33 with ready-state glass directly below at 38-42.
        List<SkyblockPlayer> members = orderedMembers(dungeon, viewer);
        for (int i = 0; i < members.size() && i < MEMBER_HEAD_SLOTS.length; i++) {
            SkyblockPlayer member = members.get(i);
            boolean ready = dungeon.isReady(member.getUuid());
            boolean self = member.getUuid().equals(viewer.getUuid());
            String memberClass = getSelectedClass(member.getUuid());

            List<String> headLore = new ArrayList<>();
            headLore.add("<gray>Class: " + (memberClass == null ? "<dark_gray>None" : "<aqua>" + memberClass));
            headLore.add("<gray>Status: " + (ready ? "<green>Ready" : "<red>Not Ready"));
            if (self) {
                headLore.add("");
                headLore.add("<yellow>Click the glass below to toggle ready!");
            }
            inv.setItemStack(MEMBER_HEAD_SLOTS[i], ItemStackCreator.getStackHead(
                    "<white>" + member.getUsername(), member.getSkin(), 1, headLore).build());

            List<String> glassLore = new ArrayList<>();
            if (self) {
                glassLore.add(ready ? "<green>You are ready!" : "<red>You are not ready!");
                glassLore.add("");
                glassLore.add(ready ? "<yellow>Click to un-ready!" : "<yellow>Click to ready up!");
            } else {
                glassLore.add("<gray>" + member.getUsername()
                        + (ready ? " <green>is ready!" : " <red>is not ready!"));
            }
            inv.setItemStack(MEMBER_GLASS_SLOTS[i], ItemStackCreator.getStack(
                    ready ? "<green>Ready" : "<red>Not Ready",
                    ready ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE,
                    1, glassLore).build());
        }

        boolean auto = isAutoReady(viewer.getUuid());
        inv.setItemStack(AUTO_READY_SLOT, ItemStackCreator.getStack(
                "<green>Toggle Auto Ready Up",
                auto ? Material.LIME_STAINED_GLASS : Material.RED_STAINED_GLASS, 1,
                "<gray>Auto ready up when joining <green>The",
                "<green>Catacombs <gray>if you have the",
                "<gray>requirements, so you don't have",
                "<gray>to!",
                "",
                auto ? "<gray>Currently: <green>Enabled!" : "<gray>Currently: <red>Disabled!",
                "",
                "<yellow>Click to toggle!"
        ).build());
        inv.setItemStack(CLOSE_SLOT, ItemStackCreator.getStack("<red>Close", Material.BARRIER, 1).build());
    }

    public static void giveDungeonOrbIfMissing(SkyblockPlayer player) {
        for (ItemStack stack : player.getInventory().getItemStacks()) {
            if (!stack.isAir() && "DUNGEON_ORB".equals(ItemNBT.getItemId(stack))) {
                return;
            }
        }
        ItemStack orb = DungeonOrb.create();
        if (player.getInventory().getItemStack(8).isAir()) {
            player.getInventory().setItemStack(8, orb);
        } else {
            player.getInventory().addItemStack(orb);
        }
        // Official Hypixel Mort dialogue when handing out the Dungeon Orb.
        player.sendMessage(text("<dark_gray>[<gold>NPC<dark_gray>] <gold>Mort<dark_gray>: <yellow>Don't forget your <gold>Dungeon Orb<yellow>!"));
        player.sendMessage(text("<dark_gray>[<gold>NPC<dark_gray>] <gold>Mort<dark_gray>: <yellow>You claimed <gold>Dungeon Orb<yellow>!"));
        player.sendMessage(text("<dark_gray>[<gold>NPC<dark_gray>] <gold>Mort<dark_gray>: <yellow>It gives each class <green>2 unique abilities <yellow>inside Dungeons!"));
        player.sendMessage(text("<dark_gray>[<gold>NPC<dark_gray>] <gold>Mort<dark_gray>: <yellow>Right click the Orb for spells, and Left click (or Drop) to use your Ultimate!"));
    }
}
