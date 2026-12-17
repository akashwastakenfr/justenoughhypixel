package fun.ascent.skyblock.dungeon.gui;

import fun.ascent.common.item.ItemStackCreator;
import fun.ascent.skyblock.dungeon.DungeonInstance;
import fun.ascent.skyblock.player.SkyblockPlayer;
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
import java.util.List;

import static fun.ascent.common.StringUtility.text;

/**
 * Ready-up menu opened by Mort inside the Catacombs starting room.
 * Every party member clicks Ready; once all are ready the run starts and
 * the dungeon doors open.
 */
public final class DungeonReadyMenu {

    private static final int READY_SLOT = 11;
    private static final int INFO_SLOT = 4;
    private static final int CLOSE_SLOT = 22;
    private static final int[] MEMBER_SLOTS = {13, 14, 15, 16, 17};

    private DungeonReadyMenu() {}

    public static void open(SkyblockPlayer player, DungeonInstance dungeon) {
        if (dungeon.isCompleted()) {
            player.sendMessage(text("<green>This dungeon has already been cleared."));
            return;
        }
        if (dungeon.isRunStarted()) {
            player.sendMessage(text("<yellow>The dungeon is already in progress!"));
            return;
        }

        Inventory inv = new Inventory(InventoryType.CHEST_3_ROW,
                text("<dark_gray>Dungeon Ready - " + dungeon.floor().shortName()));

        ItemStack filler = ItemStack.builder(Material.GRAY_STAINED_GLASS_PANE)
                .customName(Component.space()).build();
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, filler);
        inv.setItemStack(CLOSE_SLOT, ItemStackCreator.getStack("<red>Close", Material.BARRIER, 1,
                "<gray>Close this menu").build());

        inv.setItemStack(INFO_SLOT, ItemStackCreator.getStack(
                "<red><bold>" + dungeon.floor().displayName(),
                Material.PAPER,
                1,
                "<gray>Boss: <red>" + dungeon.bossDisplayName(),
                "<gray>Mobs: <white>" + dungeon.totalNormalMobs(),
                "",
                "<gray>Everyone must click <green>Ready Up<gray>.",
                "<gray>The dungeon starts automatically",
                "<gray>once the whole party is ready."
        ).build());

        Runnable refresh = () -> {
            boolean ready = dungeon.isReady(player.getUuid());
            boolean allReady = dungeon.allMembersReady();
            List<Component> readyLore = new ArrayList<>();
            if (ready) {
                readyLore.add(text("<green>You are ready!"));
                readyLore.add(text(allReady ? "<green>Starting the dungeon..." : "<gray>Waiting for party members..."));
                readyLore.add(text("<yellow>Click to un-ready"));
            } else {
                readyLore.add(text("<gray>Click to ready up!"));
                readyLore.add(text("<dark_gray>Your party must all be ready."));
            }
            inv.setItemStack(READY_SLOT, ItemStackCreator.getStack(
                    ready ? "<green><bold>READY" : "<yellow><bold>Ready Up",
                    ready ? Material.LIME_CONCRETE : Material.LIGHT_GRAY_CONCRETE,
                    1,
                    readyLore
            ).build());

            int i = 0;
            for (SkyblockPlayer member : dungeon.members().values()) {
                if (i >= MEMBER_SLOTS.length) break;
                boolean memberReady = dungeon.isReady(member.getUuid());
                inv.setItemStack(MEMBER_SLOTS[i++], ItemStackCreator.getStackHead(
                        (memberReady ? "<green>" : "<yellow>") + member.getUsername(),
                        member.getSkin(),
                        1,
                        (memberReady ? "<green>✔ Ready" : "<red>✘ Not Ready"),
                        "<gray>Click to view profile"
                ).build());
            }
        };
        refresh.run();

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            if (!(event.getPlayer() instanceof SkyblockPlayer clicker)) return;
            event.setCancelled(true);
            int slot = event.getSlot();
            if (slot == CLOSE_SLOT) {
                clicker.closeInventory();
                return;
            }
            if (slot == READY_SLOT) {
                if (dungeon.isRunStarted()) {
                    clicker.closeInventory();
                    return;
                }
                dungeon.toggleReady(clicker);
                clicker.playSound(Sound.sound(
                        dungeon.isReady(clicker.getUuid()) ? Key.key("block.note_block.pling") : Key.key("block.note_block.bass"),
                        Sound.Source.PLAYER, 0.8f, dungeon.isReady(clicker.getUuid()) ? 1.6f : 0.8f));
                refresh.run();
                return;
            }
            for (int i = 0; i < MEMBER_SLOTS.length; i++) {
                if (slot == MEMBER_SLOTS[i]) {
                    int idx = 0;
                    for (SkyblockPlayer member : dungeon.members().values()) {
                        if (idx++ == i) {
                            clicker.sendMessage(text("<gold>" + member.getUsername() + " <gray>- "
                                    + (dungeon.isReady(member.getUuid()) ? "<green>Ready" : "<red>Not Ready")));
                            break;
                        }
                    }
                }
            }
        });

        player.openInventory(inv);
        giveDungeonOrbIfMissing(player);
    }

    public static void giveDungeonOrbIfMissing(SkyblockPlayer player) {
        for (ItemStack stack : player.getInventory().getItemStacks()) {
            if (!stack.isAir() && "DUNGEON_ORB".equals(fun.ascent.skyblock.item.ItemNBT.getItemId(stack))) {
                return;
            }
        }
        ItemStack orb = fun.ascent.skyblock.item.items.misc.DungeonOrb.create();
        if (player.getInventory().getItemStack(8).isAir()) {
            player.getInventory().setItemStack(8, orb);
        } else {
            player.getInventory().addItemStack(orb);
        }
        player.sendMessage(text("<gold>Mort <gray>gave you a <yellow>Dungeon Orb<gray>!"));
    }
}
