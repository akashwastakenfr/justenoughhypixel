package fun.ascent.skyblock.hotm;

import fun.ascent.skyblock.hotm.upgrade.*;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.profiles.ProfilePlayer;
import net.kyori.adventure.text.Component;
import net.minestom.server.entity.PlayerSkin;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.click.Click;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.network.player.ResolvableProfile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static fun.ascent.common.StringUtility.text;
import static fun.ascent.skyblock.player.stats.Stats.*;
import static net.minestom.server.component.DataComponents.*;

public class HotmTree {

    public static final int MAX_LEVEL = 10;

    // HOTM 1 is the starting tier (0 XP). XP_THRESHOLDS[0] is the XP needed
    // to go from tier 1 -> 2, ..., XP_THRESHOLDS[8] is tier 9 -> 10.
    private static final int[] XP_THRESHOLDS = {
            3_000, 9_000, 25_000, 60_000, 100_000, 150_000, 210_000, 290_000, 400_000
    };

    private static final String HOTM_SKULL_TEXTURE =
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQu" +
                    "bmV0L3RleHR1cmUvODZmMDZlYWEzMDA0YWVlZDA5YjNkNWI0NWQ5NzZkZTU4NGU2OTFjMGU5" +
                    "Y2FkZTEzMzYzNWRlOTNkMjNiOWVkYiJ9fX0=";

    public static final List<HotmUpgrade> ALL = List.of(
            new GemstoneInfusion(), new GiftsFromTheDeparted(), new FrozenSolid(),
            new DeadMansChest(), new Excavator(), new RagsToRiches(), new HazardousMiner(),
            new Surveyor(), new SubzeroMining(), new EagerAdventurer(),
            new KeenEye(), new WarmHearted(), new DustCollector(), new DailyGrind(),
            new StrongArm(), new NoStoneUnturned(), new MineshaftMayhem(),
            new MiningSpeed2(), new PowderBuff(), new MiningFortune2(),
            new VeinSeekder(), new LonesomeMiner(), new Professional(), new Mole(),
            new Fortunate(), new GreatExplorer(), new ManiacMiner(),
            new GoblinKiller(), new PeakOfTheMountain(), new StarPowder(),
            new SkyMall(), new MiningMadness(), new SeasonedMineman(), new EfficientMiner(),
            new Orbiter(), new FrontLoaded(), new PrecisionMining(),
            new LuckOfTheCave(), new DailyPowder(), new Crystallized(),
            new MiningSpeedBoost(), new TitaniumInsanium(), new MiningFortune(),
            new QuickForge(), new Pickobulus(),
            new MiningSpeed(),
            new MiningMaster()
    );

    private static final int[] TIER_START = {0, 7, 10, 17, 20, 27, 30, 37, 40, 45};
    private static final int[][] TIER_COLS = {
            {1, 2, 3, 4, 5, 6, 7},
            {2, 4, 6},
            {1, 2, 3, 4, 5, 6, 7},
            {2, 4, 6},
            {1, 2, 3, 4, 5, 6, 7},
            {2, 4, 6},
            {1, 2, 3, 4, 5, 6, 7},
            {2, 4, 6},
            {2, 3, 4, 5, 6},
            {4}
    };

    private final SkyblockPlayer player;
    private final HotmData data;

    private HotmTree(SkyblockPlayer player, HotmData data) {
        this.player = player;
        this.data = data;
    }

    /**
     * Builds a tree view for the player's active profile and reconciles HOTM
     * stat bonuses with the persisted profile stats.
     */
    public static HotmTree of(SkyblockPlayer player) {
        if (player == null) return null;
        ProfilePlayer profile = player.getActiveProfileData();
        if (profile == null) return null;
        if (profile.hotmData == null) {
            profile.hotmData = new HotmData();
        }
        HotmTree tree = new HotmTree(player, profile.hotmData);
        applyStats(profile, tree.data);
        return tree;
    }

    public static HotmUpgrade findById(String id) {
        if (id == null) return null;
        for (HotmUpgrade upgrade : ALL) {
            if (upgrade.id().equalsIgnoreCase(id)) return upgrade;
        }
        return null;
    }

    public static HotmUpgrade findByClass(Class<? extends HotmUpgrade> type) {
        if (type == null) return null;
        for (HotmUpgrade upgrade : ALL) {
            if (upgrade.getClass() == type) return upgrade;
        }
        return null;
    }

    public static int xpForNextLevel(int level) {
        if (level >= MAX_LEVEL) return 0;
        if (level < 1) level = 1;
        return XP_THRESHOLDS[level - 1];
    }

    public static int tokensForLevel(int level) {
        if (level == 1) return 1;
        if (level < 1 || level > MAX_LEVEL) return 0;
        return level == 7 ? 3 : 2;
    }

    /** Core of the Mountain token rewards: levels 5, 7 and 10 (level 1 grants a Pickaxe Ability Level). */
    public static int peakTokenReward(int level) {
        return switch (level) {
            case 5 -> 1;
            case 7 -> 1;
            case 10 -> 2;
            default -> 0;
        };
    }

    public record XpResult(int oldLevel, int newLevel, int tokensGained) {
    }

    public record UpgradeOutcome(boolean success, String message, boolean unlocked,
                                 int fromLevel, int toLevel, int tokensDelta, int spentPowder) {
    }

    private static UpgradeOutcome fail(String message) {
        return new UpgradeOutcome(false, message, false, 0, 0, 0, 0);
    }

    public int getLevel(HotmUpgrade u) {
        if (u == null || data.upgradeLevels == null) return 0;
        return Math.max(0, data.upgradeLevels.getOrDefault(u.id(), 0));
    }

    public boolean isEnabled(HotmUpgrade u) {
        if (u == null || data.upgradeEnabled == null) return true;
        return data.upgradeEnabled.getOrDefault(u.id(), true);
    }

    public int getPowder(Powder p) {
        if (p == null || data.powder == null) return 0;
        return Math.max(0, data.powder.getOrDefault(p.id(), 0));
    }

    public void addPowder(Powder p, int amount) {
        if (p == null || amount == 0) return;
        if (data.powder == null) data.powder = new HashMap<>();
        long sum = (long) getPowder(p) + amount;
        int clamped = (int) Math.max(0, Math.min(Integer.MAX_VALUE, sum));
        data.powder.put(p.id(), clamped);
    }

    /** Adds powder after applying Powder Buff (Mithril/Gemstone only). */
    public int addMiningPowder(Powder p, int baseAmount) {
        int gained = powderGain(data, p, baseAmount);
        if (gained > 0) addPowder(p, gained);
        return gained;
    }

    public int getDataLevel() {
        return data.level;
    }

    public String getActiveAbilityId() {
        return data.activeAbilityId;
    }

    @SuppressWarnings("unchecked")
    public <T extends HotmUpgrade> T get(Class<T> type) {
        return (T) ALL.stream()
                .filter(u -> u.getClass() == type)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown upgrade: " + type.getSimpleName()));
    }

    public boolean canUnlock(HotmUpgrade u) {
        return canUnlock(data, u);
    }

    public static boolean canUnlock(HotmData data, HotmUpgrade u) {
        if (data == null || u == null) return false;
        if (data.level < u.tierRequirement()) return false;
        return prereqsMet(data, u);
    }

    private static boolean prereqsMet(HotmData data, HotmUpgrade u) {
        List<Class<? extends HotmUpgrade>> prereqs = u.prerequisites();
        if (prereqs == null || prereqs.isEmpty()) return true;
        for (Class<? extends HotmUpgrade> prereqClass : prereqs) {
            HotmUpgrade prereq = findByClass(prereqClass);
            if (prereq != null && levelOf(data, prereq.id()) > 0) return true;
        }
        return false;
    }

    private static int levelOf(HotmData data, String id) {
        if (data == null || data.upgradeLevels == null) return 0;
        return Math.max(0, data.upgradeLevels.getOrDefault(id, 0));
    }

    private static boolean enabledOf(HotmData data, String id) {
        if (data == null || data.upgradeEnabled == null) return true;
        return data.upgradeEnabled.getOrDefault(id, true);
    }

    /** Level after considering the right-click enabled toggle. */
    private static int effectiveLevel(HotmData data, String id) {
        if (!enabledOf(data, id)) return 0;
        return levelOf(data, id);
    }

    // ------------------------------------------------------------- XP / level

    /** Pure XP/level mutation used by the tree, commissions and probes. */
    public static XpResult addXpTo(HotmData data, int xp) {
        if (data == null) return new XpResult(0, 0, 0);
        int oldLevel = data.level;
        int oldTokens = data.tokens;
        if (xp <= 0) return new XpResult(oldLevel, oldLevel, 0);
        if (data.level >= MAX_LEVEL) {
            data.level = MAX_LEVEL;
            data.xp = 0;
            return new XpResult(oldLevel, oldLevel, 0);
        }
        if (data.level < 1) data.level = 1;

        long total = (long) data.xp + xp;
        boolean leveled = false;
        while (data.level < MAX_LEVEL) {
            int needed = xpForNextLevel(data.level);
            if (needed <= 0 || total < needed) break;
            total -= needed;
            data.level++;
            data.tokens += tokensForLevel(data.level);
            leveled = true;
        }
        if (data.level >= MAX_LEVEL) {
            data.level = MAX_LEVEL;
            data.xp = 0;
        } else {
            data.xp = (int) Math.min(Integer.MAX_VALUE, total);
        }
        int gained = data.tokens - oldTokens;
        if (!leveled && gained == 0 && oldLevel == data.level) {
            return new XpResult(oldLevel, data.level, 0);
        }
        return new XpResult(oldLevel, data.level, gained);
    }

    public void addXp(int xp) {
        if (xp <= 0 || data == null) return;
        XpResult result = addXpTo(data, xp);
        if (player == null || result.newLevel() <= result.oldLevel()) return;
        player.sendMessage(text("<light_purple><bold>HOTM LEVEL UP! <reset><gray>You are now <light_purple>Heart of the Mountain "
                + result.newLevel() + "<gray>."));
        if (result.tokensGained() > 0) {
            player.sendMessage(text(" <dark_purple>+" + result.tokensGained() + " Token"
                    + (result.tokensGained() == 1 ? "" : "s") + " of the Mountain"));
        }
    }

    // --------------------------------------------------------- upgrade actions

    public static UpgradeOutcome unlockWithData(HotmData data, HotmUpgrade u) {
        if (data == null || u == null) return fail("Invalid upgrade.");
        if (data.upgradeLevels == null) data.upgradeLevels = new HashMap<>();
        int current = levelOf(data, u.id());
        if (current > 0) return fail("Already unlocked!");
        if (data.level < u.tierRequirement()) {
            return fail("You need HOTM Level " + u.tierRequirement() + " to unlock this!");
        }
        if (!prereqsMet(data, u)) {
            return fail("You must unlock a prerequisite upgrade first!");
        }
        boolean free = u.freeUnlock();
        if (!free) {
            if (data.tokens < 1) return fail("You don't have any Tokens of the Mountain!");
            data.tokens--;
        }
        data.upgradeLevels.put(u.id(), 1);
        if (u instanceof PickaxeAbility && (data.activeAbilityId == null || data.activeAbilityId.isBlank())) {
            data.activeAbilityId = u.id();
        }
        int tokensDelta = free ? 0 : -1;
        StringBuilder message = new StringBuilder("Unlocked " + u.name() + "!");
        if (u instanceof PeakOfTheMountain) {
            int reward = peakTokenReward(1);
            if (reward > 0) {
                data.tokens += reward;
                tokensDelta += reward;
                message.append(" (+").append(reward).append(" Token of the Mountain)");
            }
        }
        return new UpgradeOutcome(true, message.toString(), true, 0, 1, tokensDelta, 0);
    }

    public static UpgradeOutcome upgradeWithData(HotmData data, HotmUpgrade u, int levels) {
        if (data == null || u == null) return fail("Invalid upgrade.");
        if (data.upgradeLevels == null) data.upgradeLevels = new HashMap<>();
        if (data.powder == null) data.powder = new HashMap<>();
        int current = levelOf(data, u.id());
        if (current <= 0) return unlockWithData(data, u);
        if (current >= u.maxLevel()) return fail("Already maxed!");

        int requested = Math.max(1, levels);
        int maxBuy = Math.min(requested, u.maxLevel() - current);
        int bought = 0;
        int spent = 0;
        for (int i = 0; i < maxBuy; i++) {
            int lv = current + i;
            Powder powder = u.powder(lv);
            if (powder == null) break;
            int price = Math.max(0, u.cost(lv));
            int have = Math.max(0, data.powder.getOrDefault(powder.id(), 0));
            if (have < price) break;
            if (price > 0) data.powder.put(powder.id(), have - price);
            spent += price;
            bought++;
        }
        if (bought == 0) {
            Powder powder = u.powder(current);
            String name = powder != null ? powder.displayName() : "Powder";
            return fail("Not enough " + name + "!");
        }

        int newLevel = current + bought;
        data.upgradeLevels.put(u.id(), newLevel);
        int tokensDelta = 0;
        if (u instanceof PeakOfTheMountain) {
            for (int l = current + 1; l <= newLevel; l++) {
                int reward = peakTokenReward(l);
                if (reward > 0) {
                    data.tokens += reward;
                    tokensDelta += reward;
                }
            }
        }
        StringBuilder message = new StringBuilder("Upgraded " + u.name() + " to level " + newLevel + "!");
        if (tokensDelta > 0) {
            message.append(" (+").append(tokensDelta).append(" Token")
                    .append(tokensDelta == 1 ? "" : "s").append(" of the Mountain)");
        }
        return new UpgradeOutcome(true, message.toString(), false, current, newLevel, tokensDelta, spent);
    }

    public static Boolean toggleEnabledWithData(HotmData data, HotmUpgrade u) {
        if (data == null || u == null) return null;
        if (levelOf(data, u.id()) <= 0) return null;
        if (data.upgradeEnabled == null) data.upgradeEnabled = new HashMap<>();
        boolean now = !enabledOf(data, u.id());
        data.upgradeEnabled.put(u.id(), now);
        return now;
    }

    public static boolean selectAbilityWithData(HotmData data, PickaxeAbility ability) {
        if (data == null || ability == null) return false;
        if (levelOf(data, ability.id()) <= 0) return false;
        data.activeAbilityId = ability.id();
        return true;
    }

    private void unlock(HotmUpgrade u) {
        UpgradeOutcome outcome = unlockWithData(data, u);
        if (!outcome.success()) {
            if (player != null) player.sendMessage(text("<red>" + outcome.message()));
            return;
        }
        if (player != null) {
            player.sendMessage(text("<green>" + outcome.message()));
            applyStats(player.getActiveProfileData());
        }
    }

    private void upgrade(HotmUpgrade u, int levels) {
        UpgradeOutcome outcome = upgradeWithData(data, u, levels);
        if (!outcome.success()) {
            if (player != null) player.sendMessage(text("<red>" + outcome.message()));
            return;
        }
        if (player != null) {
            player.sendMessage(text("<green>" + outcome.message()));
            applyStats(player.getActiveProfileData());
        }
    }

    private void toggleEnabled(HotmUpgrade u) {
        Boolean now = toggleEnabledWithData(data, u);
        if (now == null || player == null) return;
        applyStats(player.getActiveProfileData());
        player.sendMessage(text(now
                ? "<green>Enabled <bold>" + u.name()
                : "<red>Disabled <bold>" + u.name()));
    }

    private void selectAbility(PickaxeAbility ability) {
        if (!selectAbilityWithData(data, ability) || player == null) {
            if (player != null) player.sendMessage(text("<red>Unlock this ability first!"));
            return;
        }
        player.sendMessage(text("<green>Selected <bold>" + ability.name() + " <green>as your active Pickaxe Ability!"));
    }

    // --------------------------------------------------------------- stat sync

    public static double miningSpeedBonus(HotmData data) {
        int ms = effectiveLevel(data, "MINING_SPEED") * 20
                + effectiveLevel(data, "MINING_SPEED_2") * 40
                + effectiveLevel(data, "EAGER_ADVENTURER") * 2
                + effectiveLevel(data, "STRONG_ARM") * 5
                + (effectiveLevel(data, "MINING_MADNESS") > 0 ? 50 : 0);
        return ms;
    }

    public static double miningFortuneBonus(HotmData data) {
        int mf = effectiveLevel(data, "MINING_FORTUNE") * 5
                + effectiveLevel(data, "MINING_FORTUNE_2") * 5
                + effectiveLevel(data, "SUBZERO_MINING")
                + effectiveLevel(data, "RAGS_TO_RICHES") * 2
                + (effectiveLevel(data, "MINING_MADNESS") > 0 ? 50 : 0);
        return mf;
    }

    public static double miningWisdomBonus(HotmData data) {
        // Seasoned Mineman: +5 + 0.1 per level (tenths avoid floating drift); 0 until unlocked.
        int level = effectiveLevel(data, "SEASONED_MINEMAN");
        if (level <= 0) return 0.0;
        return (50 + level) / 10.0;
    }

    public static double coldResistanceBonus(HotmData data) {
        // Warm Hearted: +0.2 Cold Resistance per level.
        return effectiveLevel(data, "WARM_HEARTED") * 2 / 10.0;
    }

    /** Mining Master: +0.1 Pristine per level. */
    public static double pristineBonus(HotmData data) {
        return effectiveLevel(data, "MINING_MASTER") / 10.0;
    }

    /** Fortunate: +5 Gemstone Fortune per level. */
    public static double gemstoneFortuneBonus(HotmData data) {
        return effectiveLevel(data, "FORTUNATE") * 5.0;
    }

    /** Titanium Insanium conversion chance in percent (2% + 0.1%/level). */
    public static double titaniumChancePercent(HotmData data) {
        int level = effectiveLevel(data, "TITANIUM_INSANIUM");
        if (level <= 0) return 0.0;
        return 2.0 + level * 0.1;
    }

    /** Powder gained after Powder Buff (Mithril/Gemstone only). */
    public static int powderGain(HotmData data, Powder powder, int baseAmount) {
        if (powder == null || baseAmount <= 0) return 0;
        double multiplier = 1.0;
        if (powder == Powder.MITHRIL || powder == Powder.GEMSTONE) {
            int buff = effectiveLevel(data, "POWDER_BUFF");
            if (buff > 0) multiplier += buff / 100.0;
        }
        long gained = Math.round(baseAmount * multiplier);
        return (int) Math.max(1, Math.min(Integer.MAX_VALUE, gained));
    }

    /**
     * Applies the delta between current HOTM bonuses and the bonuses last
     * recorded in {@link HotmData}. Safe to call repeatedly.
     */
    public void applyStats(ProfilePlayer profile) {
        applyStats(profile, data);
    }

    public static void applyStats(ProfilePlayer profile, HotmData data) {
        if (profile == null || data == null) return;
        double speed = miningSpeedBonus(data);
        double fortune = miningFortuneBonus(data);
        double wisdom = miningWisdomBonus(data);
        double cold = coldResistanceBonus(data);
        double pristine = pristineBonus(data);
        double gemstoneFortune = gemstoneFortuneBonus(data);

        double dSpeed = speed - data.appliedMiningSpeed;
        double dFortune = fortune - data.appliedMiningFortune;
        double dWisdom = wisdom - data.appliedMiningWisdom;
        double dCold = cold - data.appliedColdResistance;
        double dPristine = pristine - data.appliedPristine;
        double dGemstoneFortune = gemstoneFortune - data.appliedGemstoneFortune;

        if (Math.abs(dSpeed) > 1e-7) profile.addToStat(MINING_SPEED, dSpeed);
        if (Math.abs(dFortune) > 1e-7) profile.addToStat(MINING_FORTUNE, dFortune);
        if (Math.abs(dWisdom) > 1e-7) profile.addToStat(MINING_WISDOM, dWisdom);
        if (Math.abs(dCold) > 1e-7) profile.addToStat(COLD_RESISTANCE, dCold);
        if (Math.abs(dPristine) > 1e-7) profile.addToStat(PRISTINE, dPristine);
        if (Math.abs(dGemstoneFortune) > 1e-7) profile.addToStat(GEMSTONE_FORTUNE, dGemstoneFortune);

        data.appliedMiningSpeed = speed;
        data.appliedMiningFortune = fortune;
        data.appliedMiningWisdom = wisdom;
        data.appliedColdResistance = cold;
        data.appliedPristine = pristine;
        data.appliedGemstoneFortune = gemstoneFortune;
    }

    // ------------------------------------------------------------------- menu

    public void openMenu(int page) {
        if (player == null || data == null) return;
        ProfilePlayer profile = player.getActiveProfileData();
        if (profile == null) {
            player.sendMessage(text("<red>No active SkyBlock profile."));
            return;
        }
        applyStats(profile);
        int safePage = page == 1 ? 1 : 0;
        Inventory inv = new Inventory(InventoryType.CHEST_6_ROW, c("<dark_purple>Heart of the Mountain"));
        Map<Integer, HotmUpgrade> slotMap = new HashMap<>();
        buildContent(inv, safePage, slotMap);

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            event.setCancelled(true);
            if (!(event.getPlayer() instanceof SkyblockPlayer clicker)) return;
            if (clicker.getActiveProfileData() == null) return;

            int slot = event.getSlot();
            if (slot == 53) {
                clicker.closeInventory();
                return;
            }
            if (slot == 48 && safePage > 0) {
                clicker.closeInventory();
                HotmTree live = of(clicker);
                if (live != null) live.openMenu(0);
                return;
            }
            if (slot == 50 && safePage < 1) {
                clicker.closeInventory();
                HotmTree live = of(clicker);
                if (live != null) live.openMenu(1);
                return;
            }
            if (slot == 49) {
                clicker.closeInventory();
                MiningCommissions.openMenu(clicker);
                return;
            }

            HotmTree live = of(clicker);
            if (live == null) return;
            HotmUpgrade upgrade = slotMap.get(slot);
            if (upgrade == null) return;

            Click click = event.getClick();
            if (upgrade instanceof PickaxeAbility ability) {
                if (click instanceof Click.Left) {
                    if (live.getLevel(ability) == 0) live.unlock(ability);
                    else live.selectAbility(ability);
                }
            } else {
                switch (click) {
                    case Click.Left left -> live.upgrade(upgrade, 1);
                    case Click.LeftShift leftShift -> live.upgrade(upgrade, 10);
                    case Click.Right right -> live.toggleEnabled(upgrade);
                    default -> {
                    }
                }
            }

            slotMap.clear();
            live.buildContent(inv, safePage, slotMap);
        });

        player.openInventory(inv);
    }

    private void buildContent(Inventory inv, int page, Map<Integer, HotmUpgrade> slotMap) {
        ItemStack filler = ItemStack.builder(Material.GRAY_STAINED_GLASS_PANE)
                .customName(Component.empty()).build();
        for (int i = 0; i < 54; i++) inv.setItemStack(i, filler);

        for (int row = 0; row < 5; row++) {
            int tierIdx = page == 0 ? row : row + 5;
            int tierNum = 10 - tierIdx;

            Material paneMat = data.level >= tierNum
                    ? Material.LIME_STAINED_GLASS_PANE
                    : Material.RED_STAINED_GLASS_PANE;
            inv.setItemStack(row * 9, ItemStack.builder(paneMat)
                    .customName(c("<gray>Tier " + tierNum)).build());

            int[] cols = TIER_COLS[tierIdx];
            for (int i = 0; i < cols.length; i++) {
                int idx = TIER_START[tierIdx] + i;
                if (idx >= ALL.size()) continue;
                HotmUpgrade upgrade = ALL.get(idx);
                int slot = row * 9 + cols[i];
                inv.setItemStack(slot, upgrade.buildItem(this));
                slotMap.put(slot, upgrade);
            }
        }

        // Mining Master is the 8th hotm 10 node; place it in the free right column.
        if (page == 0) {
            HotmUpgrade miningMaster = findById("MINING_MASTER");
            if (miningMaster != null) {
                inv.setItemStack(8, miningMaster.buildItem(this));
                slotMap.put(8, miningMaster);
            }
        }

        inv.setItemStack(45, buildInfoItem());
        inv.setItemStack(46, buildPowderItem());
        if (page > 0) inv.setItemStack(48, ItemStack.builder(Material.ARROW)
                .customName(c("<green>Tiers 6-10")).build());
        inv.setItemStack(49, ItemStack.builder(Material.CLOCK)
                .customName(c("<gold><bold>Mining Commissions"))
                .lore(List.of(c("<gray>View and claim your daily"), c("<gray>Dwarven Mines commissions."),
                        Component.empty(), c("<yellow>Click to open!")))
                .build());
        if (page < 1) inv.setItemStack(50, ItemStack.builder(Material.ARROW)
                .customName(c("<green>Tiers 1-5")).build());
        inv.setItemStack(53, ItemStack.builder(Material.BARRIER)
                .customName(c("<red>Close")).build());
    }

    private ItemStack buildInfoItem() {
        String xpLine = data.level < MAX_LEVEL
                ? "<gray>XP: <green>" + fmt(data.xp) + "<dark_gray>/<green>" + fmt(xpForNextLevel(data.level))
                : "<gray>XP: <green>MAX";

        return ItemStack.builder(Material.PLAYER_HEAD)
                .set(PROFILE, new ResolvableProfile(new PlayerSkin(HOTM_SKULL_TEXTURE, "")))
                .customName(c("<dark_purple>Heart of the Mountain"))
                .lore(List.of(
                        c("<dark_gray>Level " + data.level + "<dark_gray>/<gray>10"),
                        c(xpLine),
                        Component.empty(),
                        c("<gray>Tokens of the Mountain: <dark_purple>" + data.tokens),
                        c("<gray>HOTM Bonuses:"),
                        c(" <gray>Mining Speed: <gold>+" + fmt(miningSpeedBonus(data))),
                        c(" <gray>Mining Fortune: <gold>+" + fmt(miningFortuneBonus(data))),
                        c(" <gray>Pristine: <dark_purple>+" + fmt(pristineBonus(data))),
                        c(" <gray>Gemstone Fortune: <gold>+" + fmt(gemstoneFortuneBonus(data))),
                        c(" <gray>Mining Wisdom: <dark_aqua>+" + fmt(miningWisdomBonus(data))),
                        c(" <gray>Cold Resistance: <aqua>+" + fmt(coldResistanceBonus(data))),
                        Component.empty(),
                        c("<gray>Left-click: upgrade/unlock"),
                        c("<gray>Shift-left: buy up to 10 levels"),
                        c("<gray>Right-click: toggle upgrade")
                ))
                .build();
    }

    private ItemStack buildPowderItem() {
        return ItemStack.builder(Material.EMERALD)
                .customName(c("<green>Powder"))
                .lore(List.of(
                        c("<dark_green>Mithril Powder: <green>" + fmt(getPowder(Powder.MITHRIL))),
                        c("<light_purple>Gemstone Powder: <light_purple>" + fmt(getPowder(Powder.GEMSTONE))),
                        c("<aqua>Glacial Powder: <aqua>" + fmt(getPowder(Powder.GLACIAL))),
                        Component.empty(),
                        c("<gray>Powder Buff: <green>+" + effectiveLevel(data, "POWDER_BUFF") + "%"),
                        c("<gray>Titanium Insanium: <green>" + fmt(titaniumChancePercent(data)) + "%")
                ))
                .build();
    }

    private static Component c(String s) {
        return text(s);
    }

    private static String fmt(int n) {
        return String.format("%,d", n);
    }

    private static String fmt(double n) {
        if (Math.abs(n - Math.rint(n)) < 1e-7) return String.format("%,.0f", n);
        return String.format("%,.1f", n);
    }
}
