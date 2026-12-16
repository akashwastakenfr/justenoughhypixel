package fun.ascent.skyblock.trade;

import fun.ascent.skyblock.entity.display.DroppedItemEntity;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.PlayerInventory;
import net.minestom.server.inventory.click.Click;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static fun.ascent.common.StringUtility.text;

public final class TradeManager {

    public static final int A_MIN = 9, A_MAX = 17;
    public static final int B_MIN = 27, B_MAX = 35;
    public static final int A_CONFIRM = 45, B_CONFIRM = 53;

    private static final long REQUEST_TIMEOUT_MS = 60_000L;
    private static final Map<UUID, PendingRequest> PENDING = new ConcurrentHashMap<>();
    private static final Map<UUID, TradeSession> SESSIONS = new ConcurrentHashMap<>();

    private record PendingRequest(UUID from, long createdAt) {}

    public static final class TradeSession {
        public final SkyblockPlayer a;
        public final SkyblockPlayer b;
        public final Inventory inventory;
        public boolean aConfirmed;
        public boolean bConfirmed;
        public boolean ended;

        TradeSession(SkyblockPlayer a, SkyblockPlayer b) {
            this.a = a;
            this.b = b;
            this.inventory = new Inventory(InventoryType.CHEST_6_ROW, text("<dark_gray>Trade"));
            fillInitial();
        }

        private void fillInitial() {
            ItemStack filler = ItemStack.builder(Material.GRAY_STAINED_GLASS_PANE)
                    .customName(Component.empty()).build();
            for (int i = 0; i < 54; i++) inventory.setItemStack(i, filler);
            for (int i = A_MIN; i <= A_MAX; i++) inventory.setItemStack(i, ItemStack.AIR);
            for (int i = B_MIN; i <= B_MAX; i++) inventory.setItemStack(i, ItemStack.AIR);
            inventory.setItemStack(4, ItemStack.builder(Material.PLAYER_HEAD)
                    .customName(text("<green>" + a.getUsername()))
                    .lore(text("<gray>Left trade slots")).build());
            inventory.setItemStack(49, ItemStack.builder(Material.PLAYER_HEAD)
                    .customName(text("<green>" + b.getUsername()))
                    .lore(text("<gray>Right trade slots")).build());
            updateConfirmButtons();
        }

        void updateConfirmButtons() {
            inventory.setItemStack(A_CONFIRM, confirmItem(a.getUsername(), aConfirmed));
            inventory.setItemStack(B_CONFIRM, confirmItem(b.getUsername(), bConfirmed));
        }

        private static ItemStack confirmItem(String name, boolean confirmed) {
            return ItemStack.builder(confirmed ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE)
                    .customName(text((confirmed ? "<green>" : "<yellow>") + name + " - Confirm Trade"))
                    .lore(text(confirmed ? "<green>Confirmed! Waiting for other player..." : "<yellow>Click to confirm your offer."))
                    .build();
        }

        boolean isOfferSlotOf(SkyblockPlayer player, int slot) {
            if (player == a) return slot >= A_MIN && slot <= A_MAX;
            if (player == b) return slot >= B_MIN && slot <= B_MAX;
            return false;
        }
    }

    private TradeManager() {}

    public static TradeSession getSession(UUID uuid) {
        return SESSIONS.get(uuid);
    }

    public static SkyblockPlayer findOnline(String name) {
        for (Player p : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
            if (p instanceof SkyblockPlayer sp && sp.getUsername().equalsIgnoreCase(name)) return sp;
        }
        return null;
    }

    public static boolean requestTrade(SkyblockPlayer sender, SkyblockPlayer target) {
        if (sender == target) {
            sender.sendMessage(text("<red>You cannot trade with yourself."));
            return false;
        }
        if (SESSIONS.containsKey(sender.getUuid()) || SESSIONS.containsKey(target.getUuid())) {
            sender.sendMessage(text("<red>One of you is already trading."));
            return false;
        }

        PendingRequest incoming = PENDING.get(sender.getUuid());
        if (incoming != null && incoming.from().equals(target.getUuid())
                && System.currentTimeMillis() - incoming.createdAt() < REQUEST_TIMEOUT_MS) {
            PENDING.remove(sender.getUuid());
            openSession(sender, target);
            return true;
        }

        PENDING.put(target.getUuid(), new PendingRequest(sender.getUuid(), System.currentTimeMillis()));
        sender.sendMessage(text("<green>Trade request sent to <yellow>" + target.getUsername() + "<green>."));
        Component accept = Component.text("[Click to accept]")
                .color(NamedTextColor.YELLOW)
                .clickEvent(ClickEvent.runCommand("/trade " + sender.getUsername()));
        target.sendMessage(text("<green>" + sender.getUsername() + " <gray>wants to trade! ").append(accept));
        target.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 0.6f, 1.4f));
        return true;
    }

    public static boolean acceptTrade(SkyblockPlayer accepter, String senderName) {
        PendingRequest pending = PENDING.get(accepter.getUuid());
        if (pending == null || System.currentTimeMillis() - pending.createdAt() > REQUEST_TIMEOUT_MS) {
            accepter.sendMessage(text("<red>No pending trade request from <yellow>" + senderName + "<red>."));
            return false;
        }
        SkyblockPlayer sender = findOnline(senderName);
        if (sender == null || !sender.getUuid().equals(pending.from())) {
            accepter.sendMessage(text("<red>No pending trade request from <yellow>" + senderName + "<red>."));
            return false;
        }
        if (SESSIONS.containsKey(accepter.getUuid()) || SESSIONS.containsKey(sender.getUuid())) {
            accepter.sendMessage(text("<red>One of you is already trading."));
            return false;
        }
        PENDING.remove(accepter.getUuid());
        openSession(sender, accepter);
        return true;
    }

    private static void openSession(SkyblockPlayer a, SkyblockPlayer b) {
        TradeSession session = new TradeSession(a, b);
        SESSIONS.put(a.getUuid(), session);
        SESSIONS.put(b.getUuid(), session);
        a.openInventory(session.inventory);
        b.openInventory(session.inventory);
        a.sendMessage(text("<green>Trading with <yellow>" + b.getUsername() + "<green>."));
        b.sendMessage(text("<green>Trading with <yellow>" + a.getUsername() + "<green>."));
        a.playSound(Sound.sound(Key.key("block.note_block.pling"), Sound.Source.PLAYER, 1f, 1.2f));
        b.playSound(Sound.sound(Key.key("block.note_block.pling"), Sound.Source.PLAYER, 1f, 1.2f));
    }

    public static void handleClick(Player rawPlayer, net.minestom.server.inventory.AbstractInventory clickedInventory,
                                   int slot, Click click) {
        if (!(rawPlayer instanceof SkyblockPlayer player)) return;
        TradeSession session = SESSIONS.get(player.getUuid());
        if (session == null) return;

        boolean topClick = clickedInventory == session.inventory
                && slot >= 0 && slot < session.inventory.getSize();
        if (topClick) {
            if (slot == A_CONFIRM && player == session.a) {
                session.aConfirmed = !session.aConfirmed;
                session.updateConfirmButtons();
                checkComplete(session);
                return;
            }
            if (slot == B_CONFIRM && player == session.b) {
                session.bConfirmed = !session.bConfirmed;
                session.updateConfirmButtons();
                checkComplete(session);
                return;
            }
            if (!session.isOfferSlotOf(player, slot)) return;
            boolean changed = manualClick(player.getInventory(), session.inventory, slot, click);
            if (changed) {
                session.aConfirmed = false;
                session.bConfirmed = false;
                session.updateConfirmButtons();
            }
            return;
        }

        int playerSlot = (clickedInventory instanceof PlayerInventory)
                ? slot
                : slot - session.inventory.getSize();
        if (playerSlot < 0 || playerSlot >= 36) return;

        boolean changed;
        if ((click instanceof Click.LeftShift || click instanceof Click.RightShift)
                && player.getInventory().getCursorItem().isAir()) {
            changed = moveIntoOffer(player, session, playerSlot);
        } else {
            changed = manualClick(player.getInventory(), player.getInventory(), playerSlot, click);
        }
        if (changed) {
            session.aConfirmed = false;
            session.bConfirmed = false;
            session.updateConfirmButtons();
        }
    }

    private static boolean moveIntoOffer(SkyblockPlayer player, TradeSession session, int fromSlot) {
        ItemStack remaining = player.getInventory().getItemStack(fromSlot);
        if (remaining.isAir()) return false;
        int min = player == session.a ? A_MIN : B_MIN;
        int max = player == session.a ? A_MAX : B_MAX;
        boolean changed = false;
        for (int i = min; i <= max && !remaining.isAir(); i++) {
            ItemStack target = session.inventory.getItemStack(i);
            if (target.isAir()) {
                session.inventory.setItemStack(i, remaining);
                remaining = ItemStack.AIR;
                changed = true;
            } else if (target.isSimilar(remaining) && target.amount() < target.material().maxStackSize()) {
                int move = Math.min(remaining.amount(), target.material().maxStackSize() - target.amount());
                session.inventory.setItemStack(i, target.withAmount(target.amount() + move));
                remaining = remaining.amount() <= move ? ItemStack.AIR : remaining.withAmount(remaining.amount() - move);
                changed = true;
            }
        }
        if (changed) {
            player.getInventory().setItemStack(fromSlot, remaining);
        }
        return changed;
    }

    public static void handleClose(SkyblockPlayer player, net.minestom.server.inventory.AbstractInventory inventory) {
        TradeSession session = SESSIONS.get(player.getUuid());
        if (session == null || session.inventory != inventory || session.ended) return;
        cancelSession(session, player.getUsername() + " closed the trade");
    }

    private static boolean manualClick(PlayerInventory playerInventory, net.minestom.server.inventory.AbstractInventory container,
                                       int slot, Click click) {
        ItemStack cursor = playerInventory.getCursorItem();
        ItemStack current = container.getItemStack(slot);

        if (click instanceof Click.Left) {
            if (cursor.isAir()) {
                if (current.isAir()) return false;
                container.setItemStack(slot, ItemStack.AIR);
                playerInventory.setCursorItem(current);
            } else if (current.isAir()) {
                container.setItemStack(slot, cursor);
                playerInventory.setCursorItem(ItemStack.AIR);
            } else if (current.isSimilar(cursor)) {
                int max = current.material().maxStackSize();
                int move = Math.min(cursor.amount(), max - current.amount());
                if (move > 0) {
                    container.setItemStack(slot, current.withAmount(current.amount() + move));
                    int left = cursor.amount() - move;
                    playerInventory.setCursorItem(left <= 0 ? ItemStack.AIR : cursor.withAmount(left));
                }
            } else {
                container.setItemStack(slot, cursor);
                playerInventory.setCursorItem(current);
            }
            return true;
        }

        if (click instanceof Click.Right) {
            if (cursor.isAir()) {
                if (current.isAir()) return false;
                int take = (current.amount() + 1) / 2;
                container.setItemStack(slot, current.amount() - take <= 0 ? ItemStack.AIR : current.withAmount(current.amount() - take));
                playerInventory.setCursorItem(current.withAmount(take));
            } else if (current.isAir()) {
                container.setItemStack(slot, cursor.withAmount(1));
                playerInventory.setCursorItem(cursor.amount() <= 1 ? ItemStack.AIR : cursor.withAmount(cursor.amount() - 1));
            } else if (current.isSimilar(cursor) && current.amount() < current.material().maxStackSize()) {
                container.setItemStack(slot, current.withAmount(current.amount() + 1));
                playerInventory.setCursorItem(cursor.amount() <= 1 ? ItemStack.AIR : cursor.withAmount(cursor.amount() - 1));
            }
            return true;
        }

        if (click instanceof Click.LeftShift || click instanceof Click.RightShift) {
            if (container != playerInventory) {
                // move offer stack back to player inventory
                if (current.isAir()) return false;
                if (playerInventory.addItemStack(current)) {
                    container.setItemStack(slot, ItemStack.AIR);
                    return true;
                }
            }
        }
        return false;
    }

    private static void checkComplete(TradeSession session) {
        if (!session.aConfirmed || !session.bConfirmed) return;

        session.ended = true;
        SESSIONS.remove(session.a.getUuid());
        SESSIONS.remove(session.b.getUuid());

        List<ItemStack> aOffer = collectAndClear(session.inventory, A_MIN, A_MAX);
        List<ItemStack> bOffer = collectAndClear(session.inventory, B_MIN, B_MAX);

        session.a.closeInventory();
        session.b.closeInventory();

        for (ItemStack stack : bOffer) giveOrDrop(session.a, stack);
        for (ItemStack stack : aOffer) giveOrDrop(session.b, stack);

        session.a.sendMessage(text("<green>Trade completed with <yellow>" + session.b.getUsername() + "<green>!"));
        session.b.sendMessage(text("<green>Trade completed with <yellow>" + session.a.getUsername() + "<green>!"));
        session.a.playSound(Sound.sound(Key.key("entity.player.levelup"), Sound.Source.PLAYER, 1f, 1.2f));
        session.b.playSound(Sound.sound(Key.key("entity.player.levelup"), Sound.Source.PLAYER, 1f, 1.2f));
    }

    private static void cancelSession(TradeSession session, String reason) {
        if (session.ended) return;
        session.ended = true;
        SESSIONS.remove(session.a.getUuid());
        SESSIONS.remove(session.b.getUuid());

        for (ItemStack stack : collectAndClear(session.inventory, A_MIN, A_MAX)) giveOrDrop(session.a, stack);
        for (ItemStack stack : collectAndClear(session.inventory, B_MIN, B_MAX)) giveOrDrop(session.b, stack);

        session.a.sendMessage(text("<red>Trade cancelled: <gray>" + reason));
        session.b.sendMessage(text("<red>Trade cancelled: <gray>" + reason));
        if (session.a.getOpenInventory() == session.inventory) session.a.closeInventory();
        if (session.b.getOpenInventory() == session.inventory) session.b.closeInventory();
    }

    private static List<ItemStack> collectAndClear(Inventory inventory, int min, int max) {
        List<ItemStack> result = new ArrayList<>();
        for (int slot = min; slot <= max; slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (!stack.isAir()) {
                result.add(stack);
                inventory.setItemStack(slot, ItemStack.AIR);
            }
        }
        return result;
    }

    private static void giveOrDrop(SkyblockPlayer player, ItemStack stack) {
        if (stack == null || stack.isAir()) return;
        if (!player.getInventory().addItemStack(stack)) {
            if (player.getInstance() != null) {
                DroppedItemEntity dropped = new DroppedItemEntity(stack, player);
                dropped.setInstance(player.getInstance(), player.getPosition().add(0, 1, 0));
            }
        }
    }
}
