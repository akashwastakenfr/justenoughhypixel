package fun.ascent.skyblock.hotm;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.profiles.ProfilePlayer;
import fun.ascent.skyblock.player.skill.SkillRegistry;
import fun.ascent.skyblock.player.skill.SkillType;
import net.kyori.adventure.text.Component;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import static fun.ascent.common.StringUtility.text;

/**
 * Daily Dwarven Mines commission board: 4 base slots (+1 with Peak of the
 * Mountain III), UTC daily refresh, progress tracking and manual claiming.
 */
public final class MiningCommissions {

    public static final int BASE_SLOTS = 4;
    public static final int MAX_SLOTS = 5;
    public static final int DAILY_BONUS_COUNT = 4;
    public static final int DAILY_BONUS_HOTM_XP = 900;
    public static final int DAILY_BONUS_POWDER = 1_600;

    private static final long DAY_MS = 86_400_000L;
    private static final int[] SLOTS_5 = {20, 21, 22, 23, 24};
    private static final int[] SLOTS_4 = {20, 21, 22, 23};
    private static final int HEADER_SLOT = 4;
    private static final int TREE_SLOT = 48;
    private static final int CLAIM_ALL_SLOT = 50;
    private static final int CLOSE_SLOT = 53;

    private static final Set<Material> MINING_BLOCKS = Set.of(
            Material.COBBLESTONE, Material.STONE, Material.DEEPSLATE, Material.COBBLED_DEEPSLATE,
            Material.COAL_ORE, Material.DEEPSLATE_COAL_ORE,
            Material.IRON_ORE, Material.DEEPSLATE_IRON_ORE,
            Material.COPPER_ORE, Material.DEEPSLATE_COPPER_ORE,
            Material.GOLD_ORE, Material.DEEPSLATE_GOLD_ORE,
            Material.REDSTONE_ORE, Material.DEEPSLATE_REDSTONE_ORE,
            Material.LAPIS_ORE, Material.DEEPSLATE_LAPIS_ORE,
            Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE,
            Material.EMERALD_ORE, Material.DEEPSLATE_EMERALD_ORE,
            Material.NETHER_QUARTZ_ORE, Material.NETHER_GOLD_ORE,
            Material.OBSIDIAN
    );

    private static final Set<Material> ORE_BLOCKS = Set.of(
            Material.COAL_ORE, Material.DEEPSLATE_COAL_ORE,
            Material.IRON_ORE, Material.DEEPSLATE_IRON_ORE,
            Material.COPPER_ORE, Material.DEEPSLATE_COPPER_ORE,
            Material.GOLD_ORE, Material.DEEPSLATE_GOLD_ORE,
            Material.REDSTONE_ORE, Material.DEEPSLATE_REDSTONE_ORE,
            Material.LAPIS_ORE, Material.DEEPSLATE_LAPIS_ORE,
            Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE,
            Material.EMERALD_ORE, Material.DEEPSLATE_EMERALD_ORE,
            Material.NETHER_QUARTZ_ORE, Material.NETHER_GOLD_ORE
    );

    private MiningCommissions() {
    }

    public record Reward(
            int hotmXp,
            int bonusHotmXp,
            double miningXp,
            double coins,
            int mithrilPowder,
            int bonusMithrilPowder,
            int totalHotmXp,
            int totalMithrilPowder
    ) {
    }

    public record ClaimResult(boolean success, String message, Reward reward, MiningCommission commission) {
        public static ClaimResult fail(String message) {
            return new ClaimResult(false, message, null, null);
        }
    }

    public record ProgressResult(int completed, boolean changed) {
        public static final ProgressResult NONE = new ProgressResult(0, false);
    }

    public static long currentDay() {
        return Math.floorDiv(System.currentTimeMillis(), DAY_MS);
    }

    public static int slots(HotmData data) {
        int slots = BASE_SLOTS;
        if (data != null && data.upgradeLevels != null
                && data.upgradeLevels.getOrDefault("PEAK_OF_THE_MOUNTAIN", 0) >= 3) {
            slots++;
        }
        return Math.min(slots, MAX_SLOTS);
    }

    /**
     * Ensures the board matches the current UTC day and available slot count.
     * Deterministic per day so relogs see the same board.
     */
    public static void ensureDaily(HotmData data) {
        if (data == null) return;
        long today = currentDay();
        if (data.commissionDay != today) {
            data.commissionDay = today;
            data.commissionBonusClaims = 0;
            data.commissions = new ArrayList<>();
        }
        if (data.commissions == null) {
            data.commissions = new ArrayList<>();
        }
        data.commissions.removeIf(c -> c == null || c.type() == null);
        for (MiningCommission c : data.commissions) {
            c.postLoad();
        }

        int targetSlots = slots(data);
        if (data.commissions.isEmpty()) {
            List<CommissionType> pool = new ArrayList<>(List.of(CommissionType.values()));
            Collections.shuffle(pool, new Random(today * 0x9E3779B97F4A7C15L));
            for (int i = 0; i < Math.min(targetSlots, pool.size()); i++) {
                data.commissions.add(new MiningCommission(pool.get(i)));
            }
        } else if (data.commissions.size() < targetSlots) {
            // Peak of the Mountain III unlocked mid-day: append the missing type.
            Set<CommissionType> existing = EnumSet.noneOf(CommissionType.class);
            for (MiningCommission c : data.commissions) {
                existing.add(c.type());
            }
            for (CommissionType type : CommissionType.values()) {
                if (data.commissions.size() >= targetSlots) break;
                if (!existing.contains(type)) {
                    data.commissions.add(new MiningCommission(type));
                }
            }
        }
    }

    /** Pure progress mutation used by listeners and probes. */
    public static ProgressResult advance(HotmData data, CommissionType type, int amount) {
        if (data == null || type == null || amount <= 0) return ProgressResult.NONE;
        ensureDaily(data);
        int completed = 0;
        boolean changed = false;
        for (MiningCommission c : data.commissions) {
            if (c == null || c.claimed || c.type() != type || c.progress >= c.target) continue;
            int old = c.progress;
            c.progress = Math.min(c.target, old + amount);
            if (c.progress != old) changed = true;
            if (old < c.target && c.progress >= c.target) completed++;
        }
        return new ProgressResult(completed, changed);
    }

    public static boolean isMiningBlock(Material material) {
        return material != null && MINING_BLOCKS.contains(material);
    }

    public static boolean isOreBlock(Material material) {
        return material != null && ORE_BLOCKS.contains(material);
    }

    public static void handleMiningBlock(SkyblockPlayer player, Material material) {
        if (player == null || material == null) return;
        ProfilePlayer profile = player.getActiveProfileData();
        if (profile == null || profile.hotmData == null) return;
        HotmData data = profile.hotmData;
        if (!isMiningBlock(material)) return;

        ensureDaily(data);

        ProgressResult mithril = advance(data, CommissionType.MITHRIL_MINER, 1);
        notifyProgress(player, CommissionType.MITHRIL_MINER, mithril);

        boolean ore = isOreBlock(material);
        if (ore) {
            notifyProgress(player, CommissionType.TITANIUM_MINER, advance(data, CommissionType.TITANIUM_MINER, 1));
            notifyProgress(player, CommissionType.REDSTONE_MINER, advance(data, CommissionType.REDSTONE_MINER, 1));
            return;
        }

        // Titanium Insanium: chance to convert Mithril (non-ore mining block) into Titanium progress.
        double chance = HotmTree.titaniumChancePercent(data);
        if (chance > 0.0 && ThreadLocalRandom.current().nextDouble(100.0) < chance) {
            ProgressResult proc = advance(data, CommissionType.TITANIUM_MINER, 1);
            if (proc.changed()) {
                player.sendMessage(text("<white>✦ Titanium Insanium! <gray>+1 Titanium progress"));
                notifyProgress(player, CommissionType.TITANIUM_MINER, proc);
            }
        }
    }

    public static void handleMobKill(SkyblockPlayer player, SkyblockMobEntity mob) {
        if (player == null || mob == null) return;
        ProfilePlayer profile = player.getActiveProfileData();
        if (profile == null || profile.hotmData == null) return;
        HotmData data = profile.hotmData;
        ensureDaily(data);

        // Simplified slayer commissions: any hostile mob counts for both.
        notifyProgress(player, CommissionType.GOBLIN_SLAYER, advance(data, CommissionType.GOBLIN_SLAYER, 1));
        notifyProgress(player, CommissionType.POWDER_GHAST, advance(data, CommissionType.POWDER_GHAST, 1));
    }

    private static void notifyProgress(SkyblockPlayer player, CommissionType type, ProgressResult result) {
        if (result == null || result.completed() <= 0) return;
        player.sendMessage(text("<green><bold>COMMISSION COMPLETE! <reset><white>" + type.displayName()
                + " <green>is ready to claim in <yellow>/hotm commissions<green>!"));
    }

    /**
     * Validates and mutates claim state (marks claimed, consumes daily bonus)
     * without touching player/profile rewards. Pure for probe verification.
     */
    public static ClaimResult claimState(HotmData data, int index) {
        if (data == null) return ClaimResult.fail("No HOTM data.");
        ensureDaily(data);
        if (index < 0 || index >= data.commissions.size()) {
            return ClaimResult.fail("That commission no longer exists.");
        }
        MiningCommission commission = data.commissions.get(index);
        CommissionType type = commission.type();
        if (type == null) return ClaimResult.fail("Invalid commission.");
        if (commission.claimed) return ClaimResult.fail("You already claimed this commission today!");
        if (!commission.isComplete()) return ClaimResult.fail("This commission is not complete yet!");

        int level = Math.max(1, Math.min(10, data.level));
        int hotmXp = CommissionType.hotmXpReward(level);
        int powder = CommissionType.mithrilPowderReward(level);
        double miningXp = CommissionType.miningXpReward(level);
        double coins = CommissionType.coinsReward(level);

        int bonusXp = 0;
        int bonusPowder = 0;
        if (data.commissionBonusClaims < DAILY_BONUS_COUNT) {
            data.commissionBonusClaims++;
            if (level < 10) {
                bonusXp = DAILY_BONUS_HOTM_XP;
            } else {
                bonusPowder = DAILY_BONUS_POWDER;
            }
        }

        commission.claimed = true;
        data.commissionsCompleted++;

        Reward reward = new Reward(
                hotmXp, bonusXp, miningXp, coins, powder, bonusPowder,
                hotmXp + bonusXp, powder + bonusPowder
        );
        return new ClaimResult(true, "Claimed " + type.displayName() + "!", reward, commission);
    }

    public static boolean claim(SkyblockPlayer player, int index) {
        if (player == null) return false;
        ProfilePlayer profile = player.getActiveProfileData();
        if (profile == null || profile.hotmData == null) return false;
        HotmData data = profile.hotmData;

        ClaimResult result = claimState(data, index);
        if (!result.success()) {
            player.sendMessage(text("<red>" + result.message()));
            return false;
        }

        CommissionType type = result.commission().type();
        Reward reward = result.reward();
        HotmTree tree = HotmTree.of(player);
        if (tree == null) {
            player.sendMessage(text("<red>Unable to apply commission rewards (no active profile)."));
            return false;
        }

        int powderGiven = tree.addMiningPowder(Powder.MITHRIL, reward.totalMithrilPowder());
        tree.addXp(reward.totalHotmXp());
        SkillRegistry.grantXp(player, SkillType.MINING, reward.miningXp());
        player.addCoins(reward.coins());

        player.sendMessage(text("<green><bold>COMMISSION COMPLETE! <reset><white>" + type.displayName()));
        player.sendMessage(text(" <gray>Rewards: <dark_green>+" + fmt(powderGiven) + " Mithril Powder"
                + " <gray>| <gold>+" + fmt(reward.coins()) + " Coins"));
        player.sendMessage(text(" <gray>| <aqua>+" + fmt(reward.miningXp()) + " Mining XP"
                + " <gray>| <light_purple>+" + fmt(reward.totalHotmXp()) + " HOTM XP"
                + (reward.bonusHotmXp() > 0 ? " <yellow>(includes +" + fmt(reward.bonusHotmXp()) + " daily bonus)" : "")));
        return true;
    }

    public static int claimAll(SkyblockPlayer player) {
        if (player == null) return 0;
        ProfilePlayer profile = player.getActiveProfileData();
        if (profile == null || profile.hotmData == null) return 0;
        HotmData data = profile.hotmData;
        ensureDaily(data);
        int claimed = 0;
        for (int i = 0; i < data.commissions.size(); i++) {
            MiningCommission commission = data.commissions.get(i);
            if (!commission.claimed && commission.isComplete() && claim(player, i)) {
                claimed++;
            }
        }
        if (claimed == 0) {
            player.sendMessage(text("<yellow>No completed unclaimed commissions to claim."));
        }
        return claimed;
    }

    // ------------------------------------------------------------------ GUI

    public static void openMenu(SkyblockPlayer player) {
        if (player == null) return;
        ProfilePlayer profile = player.getActiveProfileData();
        if (profile == null || profile.hotmData == null) {
            player.sendMessage(text("<red>No active SkyBlock profile."));
            return;
        }
        HotmData data = profile.hotmData;
        ensureDaily(data);

        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, c("<dark_green>Mining Commissions"));
        render(inv, player, data);

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            event.setCancelled(true);
            if (!(event.getPlayer() instanceof SkyblockPlayer clicker)) return;
            ProfilePlayer clickProfile = clicker.getActiveProfileData();
            if (clickProfile == null || clickProfile.hotmData == null) return;
            HotmData clickData = clickProfile.hotmData;
            ensureDaily(clickData);

            int slot = event.getSlot();
            if (slot == CLOSE_SLOT || slot == HEADER_SLOT) {
                clicker.closeInventory();
                return;
            }
            if (slot == TREE_SLOT) {
                clicker.closeInventory();
                HotmTree tree = HotmTree.of(clicker);
                if (tree != null) tree.openMenu(0);
                return;
            }
            if (slot == CLAIM_ALL_SLOT) {
                claimAll(clicker);
                render(inv, clicker, clickData);
                return;
            }
            int index = commissionIndexForSlot(slot, clickData.commissions.size());
            if (index >= 0) {
                claim(clicker, index);
                render(inv, clicker, clickData);
            }
        });

        player.openInventory(inv);
    }

    private static int[] commissionSlots(int count) {
        if (count >= 5) return SLOTS_5;
        return SLOTS_4;
    }

    private static int commissionIndexForSlot(int slot, int count) {
        int[] slots = commissionSlots(count);
        for (int i = 0; i < slots.length && i < count; i++) {
            if (slots[i] == slot) return i;
        }
        return -1;
    }

    private static void render(Inventory inv, SkyblockPlayer player, HotmData data) {
        ItemStack filler = ItemStack.builder(Material.GRAY_STAINED_GLASS_PANE)
                .customName(Component.empty()).build();
        for (int i = 0; i < 54; i++) {
            inv.setItemStack(i, filler);
        }

        inv.setItemStack(HEADER_SLOT, buildHeaderItem(data));

        List<MiningCommission> commissions = data.commissions;
        int[] slots = commissionSlots(commissions.size());
        for (int i = 0; i < commissions.size() && i < slots.length; i++) {
            inv.setItemStack(slots[i], buildCommissionItem(commissions.get(i), data));
        }

        inv.setItemStack(TREE_SLOT, ItemStack.builder(Material.NETHER_STAR)
                .customName(c("<light_purple><bold>Heart of the Mountain"))
                .lore(List.of(c("<gray>Open the HOTM skill tree."), Component.empty(),
                        c("<yellow>Click to open!")))
                .build());
        inv.setItemStack(CLAIM_ALL_SLOT, ItemStack.builder(Material.CHEST)
                .customName(c("<green><bold>Claim All Completed"))
                .lore(List.of(c("<gray>Claims every completed, unclaimed"), c("<gray>commission on your board."),
                        Component.empty(), c("<yellow>Click to claim!")))
                .build());
        inv.setItemStack(CLOSE_SLOT, ItemStack.builder(Material.BARRIER)
                .customName(c("<red>Close"))
                .build());
    }

    private static ItemStack buildHeaderItem(HotmData data) {
        String xpLine;
        if (data.level >= 10) {
            xpLine = "<gray>HOTM XP: <green>MAX";
        } else {
            int needed = HotmTree.xpForNextLevel(data.level);
            xpLine = "<gray>HOTM XP: <green>" + fmt(data.xp) + "<dark_gray>/<green>" + fmt(needed);
        }
        String bonusLine = data.level >= 10
                ? "<yellow>Daily Bonus: <dark_green>+1,600 Mithril Powder"
                : "<yellow>Daily Bonus: <light_purple>+900 HOTM XP";
        List<Component> lore = new ArrayList<>();
        long mithril = data.powder != null ? data.powder.getOrDefault(Powder.MITHRIL.id(), 0) : 0;
        lore.add(c("<gray>HOTM Level: <light_purple>" + data.level + "<dark_gray>/<gray>10"));
        lore.add(c(xpLine));
        lore.add(c("<gray>Tokens of the Mountain: <dark_purple>" + data.tokens));
        lore.add(c("<gray>Mithril Powder: <dark_green>" + fmt((int) Math.min(Integer.MAX_VALUE, Math.max(0, mithril)))));
        lore.add(Component.empty());
        lore.add(c(bonusLine + " <gray>(" + data.commissionBonusClaims + "/" + DAILY_BONUS_COUNT + " claimed today)"));
        lore.add(c("<gray>Commissions Completed: <white>" + fmt(data.commissionsCompleted)));
        lore.add(Component.empty());
        lore.add(c("<gray>Board resets daily at <yellow>00:00 UTC"));
        lore.add(c("<gray>Commission Slots: <green>" + slots(data)));

        return ItemStack.builder(Material.CLOCK)
                .customName(c("<gold><bold>Mining Commissions"))
                .lore(lore)
                .build();
    }

    private static ItemStack buildCommissionItem(MiningCommission commission, HotmData data) {
        CommissionType type = commission.type();
        if (type == null) {
            return ItemStack.builder(Material.BARRIER).customName(c("<red>Invalid Commission")).build();
        }
        boolean complete = commission.isComplete();
        boolean claimed = commission.claimed;
        String nameColor = claimed ? "<gray>" : complete ? "<green>" : "<gold>";

        List<Component> lore = new ArrayList<>();
        lore.add(c("<white>" + type.objective()));
        for (String note : type.notes()) {
            lore.add(c("<gray>" + note));
        }
        lore.add(Component.empty());
        lore.add(c("<gray>Progress: <green>" + commission.progress + "<dark_gray>/<green>" + commission.target
                + " <dark_gray>(" + percent(commission.progress, commission.target) + "%)"));

        int level = Math.max(1, Math.min(10, data.level));
        int hotmXp = CommissionType.hotmXpReward(level);
        int powder = CommissionType.mithrilPowderReward(level);
        double miningXp = CommissionType.miningXpReward(level);
        double coins = CommissionType.coinsReward(level);

        lore.add(Component.empty());
        lore.add(c("<gray>Rewards:"));
        lore.add(c("<dark_green> + " + fmt(powder) + " Mithril Powder"));
        lore.add(c("<gold> + " + fmt(coins) + " Coins"));
        lore.add(c("<aqua> + " + fmt(miningXp) + " Mining XP"));
        lore.add(c("<light_purple> + " + fmt(hotmXp) + " HOTM XP"));

        if (!claimed && data.commissionBonusClaims < DAILY_BONUS_COUNT) {
            if (level < 10) {
                lore.add(c("<yellow> + " + fmt(DAILY_BONUS_HOTM_XP) + " Daily Bonus HOTM XP"));
            } else {
                lore.add(c("<yellow> + " + fmt(DAILY_BONUS_POWDER) + " Daily Bonus Mithril Powder"));
            }
        } else if (!claimed) {
            lore.add(c("<dark_gray>Daily bonus already claimed today (" + data.commissionBonusClaims
                    + "/" + DAILY_BONUS_COUNT + ")."));
        }

        lore.add(Component.empty());
        if (claimed) {
            lore.add(c("<green>CLAIMED"));
        } else if (complete) {
            lore.add(c("<yellow>Click to claim!"));
        } else {
            lore.add(c("<gray>In progress..."));
        }

        return ItemStack.builder(type.icon())
                .customName(c(nameColor + "<bold>" + type.displayName()))
                .lore(lore)
                .build();
    }

    private static int percent(int progress, int target) {
        if (target <= 0) return 0;
        return Math.max(0, Math.min(100, (int) Math.round(progress * 100.0 / target)));
    }

    private static Component c(String miniMessage) {
        return text(miniMessage);
    }

    private static String fmt(int n) {
        return String.format("%,d", n);
    }

    private static String fmt(double n) {
        return String.format("%,.0f", n);
    }
}
