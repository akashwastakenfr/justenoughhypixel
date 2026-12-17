package fun.ascent.skyblock.slayer;

import fun.ascent.skyblock.entity.mob.SkyblockMobEntity;
import fun.ascent.skyblock.entity.mob.mobs.graveyard.GraveyardZombie;
import fun.ascent.skyblock.events.PlayerKillMobEvent;
import fun.ascent.skyblock.item.Rarity;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.actionbar.ActionBar;
import fun.ascent.skyblock.player.level.causes.LevelCause;
import fun.ascent.skyblock.player.profiles.ProfilePlayer;
import fun.ascent.skyblock.player.skill.SkillType;
import fun.ascent.skyblock.player.stats.Stats;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.Player;
import net.minestom.server.event.GlobalEventHandler;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.item.Material;
import net.minestom.server.timer.TaskSchedule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import static fun.ascent.common.StringUtility.text;

/**
 * Core Slayer gameplay: quests, Combat XP progress, boss spawning/cleanup,
 * exact drops, level rewards and permanent stat application.
 */
public final class SlayerManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(SlayerManager.class);
    private static final AtomicBoolean INITIALIZED = new AtomicBoolean(false);
    private static final String BONUS_EFFECT = "slayer_bonuses";
    private static final int BONUS_DURATION_SECONDS = 30 * 24 * 60 * 60; // reapplied on join/level change
    private static final int[] BITS_REWARD = {0, 2, 5, 8, 12, 15};

    private static final Map<UUID, SlayerState> STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, SlayerBossEntity> ACTIVE_BOSSES = new ConcurrentHashMap<>();

    private SlayerManager() {
    }

    public static void init() {
        if (!INITIALIZED.compareAndSet(false, true)) return;
        try {
            GlobalEventHandler handler = MinecraftServer.getGlobalEventHandler();
            handler.addListener(PlayerKillMobEvent.class, SlayerManager::onKill);
            handler.addListener(PlayerSpawnEvent.class, SlayerManager::onJoin);
            handler.addListener(PlayerDisconnectEvent.class, SlayerManager::onQuit);
        } catch (RuntimeException e) {
            LOGGER.warn("Failed to register Slayer listeners: {}", e.getMessage());
        }
        SlayerContentProbe.logValidation();
    }

    private static void onJoin(PlayerSpawnEvent event) {
        if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
        if (player.getActiveProfileData() == null) return;
        try {
            SlayerState state = state(player);
            applyBonuses(player, state);
        } catch (RuntimeException e) {
            LOGGER.warn("Failed to apply Slayer bonuses on spawn for {}: {}", player.getUuid(), e.getMessage());
        }
    }

    private static void onQuit(PlayerDisconnectEvent event) {
        if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
        UUID uuid = player.getUuid();
        SlayerState state = STATES.remove(uuid);
        SlayerBossEntity boss = ACTIVE_BOSSES.remove(uuid);
        if (state != null) {
            SlayerState.ActiveQuest active = state.getActiveQuest();
            if (boss != null) {
                boss.markResolved();
                if (!boss.isRemoved()) boss.remove();
                if (active != null) state.setActiveQuest(null);
            }
            SlayerStorage.save(uuid, state);
        } else if (boss != null) {
            boss.markResolved();
            if (!boss.isRemoved()) boss.remove();
        }
    }

    public static SlayerState state(SkyblockPlayer player) {
        return STATES.computeIfAbsent(player.getUuid(), SlayerStorage::load);
    }

    public static SlayerBossEntity activeBoss(UUID playerId) {
        return ACTIVE_BOSSES.get(playerId);
    }

    public static int combatLevel(SkyblockPlayer player) {
        ProfilePlayer profile = player.getActiveProfileData();
        if (profile == null || profile.skillData == null) return 0;
        try {
            return profile.skillData.getLevel(SkillType.COMBAT);
        } catch (RuntimeException e) {
            return 0;
        }
    }

    public static long questCost(SlayerState state, SlayerType type, int tier) {
        long base = type.tier(tier).coinCost();
        if (state.getLevel(SlayerType.ZOMBIE) >= 7
                && state.getLevel(SlayerType.SPIDER) >= 7
                && state.getLevel(SlayerType.WOLF) >= 7) {
            return Math.round(base * 0.96);
        }
        return base;
    }

    public static boolean lineUnlocked(SlayerState state, SlayerType type) {
        return switch (type) {
            case ZOMBIE -> true;
            case SPIDER -> state.getHighestTier(SlayerType.ZOMBIE) >= 2;
            case WOLF -> state.getHighestTier(SlayerType.SPIDER) >= 2;
        };
    }

    /** Returns a player-facing requirement failure, or null when the quest may start. */
    public static String requirementError(SkyblockPlayer player, SlayerState state, SlayerType type, int tier) {
        if (tier < 1 || tier > SlayerType.MAX_TIER) return "Invalid tier.";
        if (!lineUnlocked(state, type)) {
            return switch (type) {
                case SPIDER -> "Requires defeating Revenant Horror Tier II!";
                case WOLF -> "Requires defeating Tarantula Broodfather Tier II!";
                default -> null;
            };
        }
        if (tier > 1 && state.getHighestTier(type) < tier - 1) {
            return "Requires defeating " + type.bossName() + " Tier " + roman(tier - 1) + "!";
        }
        int combatReq = switch (tier) {
            case 2 -> 5;
            case 3 -> 10;
            case 4 -> 15;
            case 5 -> 25;
            default -> 0;
        };
        if (combatReq > 0 && combatLevel(player) < combatReq) {
            return "Requires Combat Level " + combatReq + "!";
        }
        if (tier >= 5 && state.getLevel(type) < 7) {
            return "Requires " + type.displayName() + " VII!";
        }
        return null;
    }

    private static String roman(int number) {
        return switch (number) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(number);
        };
    }

    public static boolean startQuest(SkyblockPlayer player, SlayerType type, int tier) {
        if (player == null || type == null) return false;
        if (player.getActiveProfileData() == null) {
            player.sendMessage(text("<red>Your profile is not loaded yet."));
            return false;
        }
        if (tier < 1 || tier > SlayerType.MAX_TIER) {
            player.sendMessage(text("<red>Invalid Slayer tier."));
            return false;
        }
        SlayerState state = state(player);
        SlayerState.ActiveQuest current = state.getActiveQuest();
        if (current != null) {
            player.sendMessage(text("<red>You already have an active Slayer Quest!"));
            return false;
        }
        String error = requirementError(player, state, type, tier);
        if (error != null) {
            player.sendMessage(text("<red>" + error));
            player.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 1f, 1f));
            return false;
        }
        long cost = questCost(state, type, tier);
        if (player.getCoins() < cost) {
            player.sendMessage(text("<red>You cannot afford this Slayer Quest! (<gold>" + cost + " Coins<red>)"));
            player.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 1f, 1f));
            return false;
        }
        player.removeCoins(cost);
        SlayerTier data = type.tier(tier);
        SlayerState.ActiveQuest quest = new SlayerState.ActiveQuest(type, tier, 0, 0, System.currentTimeMillis());
        state.setActiveQuest(quest);
        SlayerStorage.save(player.getUuid(), state);

        player.sendMessage(text("<dark_purple><bold>SLAYER QUEST STARTED!"));
        player.sendMessage(text("<gray>Slayer Quest: " + type.color() + data.bossName() + " " + roman(tier)));
        player.sendMessage(text("<gray>Slay " + type.displayName().replace(" Slayer", "") + " mobs to earn <aqua>"
                + data.requiredCombatXp() + " Combat XP <gray>and summon the boss!"));
        player.sendMessage(text("<gray>Use <yellow>/slayer summon <gray>when the boss is ready."));
        player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 1f, 1.2f));
        showQuestBar(player, quest);
        return true;
    }

    public static boolean cancelQuest(SkyblockPlayer player) {
        if (player == null) return false;
        SlayerState state = state(player);
        SlayerState.ActiveQuest quest = state.getActiveQuest();
        if (quest == null) {
            player.sendMessage(text("<red>You don't have an active Slayer Quest."));
            return false;
        }
        if (quest.isBossSpawned()) {
            player.sendMessage(text("<red>You cannot cancel a quest while your boss is alive!"));
            return false;
        }
        state.setActiveQuest(null);
        SlayerStorage.save(player.getUuid(), state);
        player.sendMessage(text("<red>Slayer Quest cancelled. No refund was given."));
        return true;
    }

    public static boolean summonBoss(SkyblockPlayer player) {
        if (player == null) return false;
        SlayerState state = state(player);
        SlayerState.ActiveQuest quest = state.getActiveQuest();
        if (quest == null) {
            player.sendMessage(text("<red>You don't have an active Slayer Quest!"));
            return false;
        }
        if (!quest.isReady()) {
            long remaining = quest.requiredCombatXp() - quest.getProgress();
            player.sendMessage(text("<red>Slayer Boss not ready! <gray>Progress: <aqua>"
                    + quest.getProgress() + "/" + quest.requiredCombatXp() + " Combat XP <gray>(<red>"
                    + remaining + " <gray>remaining)"));
            return false;
        }
        if (quest.isBossSpawned() || ACTIVE_BOSSES.containsKey(player.getUuid())) {
            player.sendMessage(text("<red>Your Slayer Boss is already active!"));
            return false;
        }
        Instance instance = player.getInstance();
        if (instance == null) {
            player.sendMessage(text("<red>Cannot summon your boss here."));
            return false;
        }
        Pos playerPos = player.getPosition();
        var dir = playerPos.direction();
        Pos spawnPos = new Pos(playerPos.x() + dir.x() * 2.5, playerPos.y(), playerPos.z() + dir.z() * 2.5,
                playerPos.yaw(), 0);
        try {
            if (!instance.isChunkLoaded(spawnPos)) instance.loadChunk(spawnPos).join();
        } catch (RuntimeException ignored) {
        }
        SlayerBossEntity boss = new SlayerBossEntity(player.getUuid(), quest.getType(), quest.getTier(), 1);
        boss.setInstance(instance, spawnPos);
        quest.setBossSpawned(true);
        ACTIVE_BOSSES.put(player.getUuid(), boss);
        SlayerStorage.save(player.getUuid(), state);

        SlayerTier data = quest.data();
        player.sendMessage(text("<dark_red><bold>SLAYER BOSS SPAWNED!"));
        player.sendMessage(text("<gray>Defeat " + quest.getType().color() + data.bossName()
                + " <gray>within " + (quest.getType() == SlayerType.WOLF ? "4:00" : "3:00") + "!"));
        player.playSound(Sound.sound(Key.key("entity.ender_dragon.growl"), Sound.Source.PLAYER, 1f, 1.2f));
        return true;
    }

    public static void handleBossTimeout(SlayerBossEntity boss) {
        if (boss == null || boss.isResolved()) return;
        boss.markResolved();
        ACTIVE_BOSSES.remove(boss.getOwnerId(), boss);
        if (!boss.isRemoved()) boss.remove();
        SkyblockPlayer owner = findPlayer(boss.getOwnerId());
        if (owner != null) {
            SlayerState state = state(owner);
            state.setActiveQuest(null);
            SlayerStorage.save(owner.getUuid(), state);
            owner.sendMessage(text("<dark_red><bold>SLAYER QUEST FAILED!"));
            owner.sendMessage(text("<red>Your Slayer Boss despawned!"));
            owner.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 1f, 1f));
        }
    }

    public static void handleSpiderPhaseOne(SlayerBossEntity boss) {
        if (boss == null) return;
        UUID ownerId = boss.getOwnerId();
        ACTIVE_BOSSES.remove(ownerId, boss);
        SkyblockPlayer owner = findPlayer(ownerId);
        Instance world = boss.getInstance();
        Pos pos = boss.getPosition();
        if (owner == null || world == null) return;

        SlayerState state = state(owner);
        SlayerState.ActiveQuest quest = state.activeQuestFor(SlayerType.SPIDER);
        if (quest == null || quest.getTier() != 5 || !quest.isBossSpawned()) return;

        SlayerBossEntity conjoined = new SlayerBossEntity(ownerId, SlayerType.SPIDER, 5, 2);
        conjoined.setInstance(world, pos);
        ACTIVE_BOSSES.put(ownerId, conjoined);
        owner.sendMessage(text("<dark_red><bold>CONJOINED BROOD HAS ARISEN!"));
        owner.playSound(Sound.sound(Key.key("entity.spider.ambient"), Sound.Source.PLAYER, 1f, 0.6f));
    }

    public static void handleBossKilled(SlayerBossEntity boss) {
        if (boss == null) return;
        UUID ownerId = boss.getOwnerId();
        ACTIVE_BOSSES.remove(ownerId, boss);
        SkyblockPlayer owner = findPlayer(ownerId);
        if (owner == null) return;

        SlayerState state = state(owner);
        SlayerType type = boss.getSlayerType();
        int tierNumber = boss.getTierNumber();
        SlayerState.ActiveQuest quest = state.activeQuestFor(type);
        boolean validQuest = quest != null && quest.getTier() == tierNumber && quest.isBossSpawned();
        if (!validQuest) return;

        SlayerTier data = boss.getTierData();
        int oldLevel = state.getLevel(type);
        long oldXp = state.getXp(type);
        long gainedXp = data.slayerXpReward();
        state.setXp(type, oldXp + gainedXp);
        state.recordTierClear(type, tierNumber);
        state.setActiveQuest(null);
        int newLevel = state.getLevel(type);

        Instance world = boss.getInstance();
        Pos deathPos = world == null ? null : boss.getPosition().add(0, 0.5, 0);

        owner.sendMessage(text("<dark_purple><bold>SLAYER QUEST COMPLETE!"));
        owner.sendMessage(text("<gray>Defeated " + type.color() + boss.displayName() + " " + roman(tierNumber)
                + "<gray>! <dark_gray>(+" + gainedXp + " " + type.displayName() + " XP)"));
        owner.playSound(Sound.sound(Key.key("ui.toast.challenge_complete"), Sound.Source.PLAYER, 1f, 1f));

        // Drops: every entry rolls independently; Magic Find scales the base chance.
        int slayerLevel = newLevel;
        double magicFind = owner.playerStat(Stats.MAGIC_FIND);
        if (type == SlayerType.WOLF) magicFind += type.bossMagicFind(slayerLevel);
        List<String> obtained = rollBossDrops(owner, world, deathPos, type, tierNumber, slayerLevel, magicFind);
        if (!obtained.isEmpty()) {
            owner.sendMessage(text("<dark_gray>Loot: <gray>" + String.join("<dark_gray>, <gray>", obtained)));
        }

        ProfilePlayer profile = owner.getActiveProfileData();
        if (profile != null) {
            profile.playerBits += BITS_REWARD[Math.min(tierNumber, 5)];
        }
        applyLevelUps(owner, state, type, oldLevel, newLevel);
        applyBonuses(owner, state);
        scheduleSlayerHeal(owner, 40.0 * tierNumber, 6 + (oldLevel / 2));
        SlayerStorage.save(owner.getUuid(), state);
    }

    private static List<String> rollBossDrops(SkyblockPlayer owner, Instance world, Pos deathPos, SlayerType type,
                                              int tierNumber, int slayerLevel, double magicFind) {
        List<String> obtained = new ArrayList<>();
        if (world == null || deathPos == null) return obtained;
        for (SlayerDrop drop : type.drops()) {
            if (!drop.availableAt(tierNumber)) continue;
            if (slayerLevel < drop.requiredSlayerLevel()) continue;
            double base = drop.baseChanceAt(tierNumber);
            double chance = Math.min(100.0, base * (1.0 + magicFind / 100.0));
            if (Math.random() * 100.0 >= chance) continue;

            int amount = drop.rollAmount(tierNumber);
            SlayerItemStacks.dropAt(owner, world,
                    deathPos.add((Math.random() - 0.5) * 0.8, 0, (Math.random() - 0.5) * 0.8),
                    SlayerItemStacks.dropStack(drop, amount));
            obtained.add(drop.displayName() + (amount > 1 ? " x" + amount : ""));
            announceDrop(owner, drop, base, magicFind);
        }
        return obtained;
    }

    private static void announceDrop(SkyblockPlayer owner, SlayerDrop drop, double baseChance, double magicFind) {
        if (baseChance >= 5.0 || drop.dye()) {
            if (drop.dye()) {
                owner.sendMessage(text("<red><bold>RARE DROP!</bold> <reset><gray>You found <red>"
                        + drop.displayName() + " <gray>(+" + Math.round(magicFind) + "% Magic Find)"));
            }
            return;
        }
        String prefix;
        if (baseChance <= 0.05) prefix = "<dark_purple><bold>PRAY TO RNGESUS!";
        else if (baseChance <= 0.15) prefix = "<red><bold>CRAZY RARE DROP!";
        else prefix = "<blue><bold>RARE DROP!";
        owner.sendMessage(text(prefix + " <reset><gray>You found <aqua>" + drop.displayName()
                + " <gray>(+" + Math.round(magicFind) + "% Magic Find)"));
        owner.playSound(Sound.sound(Key.key("entity.player.levelup"), Sound.Source.PLAYER, 0.8f, 1.2f));
    }

    private static void applyLevelUps(SkyblockPlayer owner, SlayerState state, SlayerType type, int oldLevel, int newLevel) {
        if (newLevel <= oldLevel) return;
        ProfilePlayer profile = owner.getActiveProfileData();
        for (int lvl = oldLevel + 1; lvl <= newLevel; lvl++) {
            if (profile != null) {
                profile.addSkyblockXp(type.skyblockXpReward(lvl), LevelCause.SLAYER_LEVEL_UP_CAUSE);
            }
            giveLevelUpGift(owner, type, lvl);
            owner.sendMessage(text("<dark_purple><bold>SLAYER LEVEL UP!"));
            owner.sendMessage(text(type.color() + type.displayName() + " " + type.romanLevel(lvl)
                    + " <dark_gray>(" + type.rank(lvl) + ")"));
            for (String line : type.rewardTextForLevel(lvl)) {
                owner.sendMessage(text("  <gray>+" + line.replaceFirst("^\\+", "")));
            }
            owner.playSound(Sound.sound(Key.key("entity.player.levelup"), Sound.Source.PLAYER, 1f, 1f));
        }
    }

    private static void giveLevelUpGift(SkyblockPlayer owner, SlayerType type, int level) {
        String itemId = null;
        String name = null;
        Material material = Material.PAPER;
        Rarity rarity = Rarity.RARE;
        if (type == SlayerType.ZOMBIE) {
            switch (level) {
                case 3 -> { itemId = "UNDEAD_CATALYST"; name = "Undead Catalyst"; material = Material.PAPER; }
                case 5 -> { itemId = "REVENANT_GENERATOR_1"; name = "Revenant Minion I"; material = Material.PLAYER_HEAD; rarity = Rarity.UNCOMMON; }
                case 6 -> { itemId = "REVENANT_CATALYST"; name = "Revenant Catalyst"; material = Material.PAPER; rarity = Rarity.EPIC; }
                default -> { }
            }
        } else if (type == SlayerType.SPIDER && level == 5) {
            itemId = "TARANTULA_GENERATOR_1";
            name = "Tarantula Minion I";
            material = Material.PLAYER_HEAD;
            rarity = Rarity.UNCOMMON;
        }
        if (itemId == null) return;
        SlayerItemStacks.giveOrDrop(owner, SlayerItemStacks.create(itemId, name, material, rarity));
    }

    private static void scheduleSlayerHeal(SkyblockPlayer player, double hpPerSecond, int seconds) {
        if (player == null || seconds <= 0) return;
        final int[] remaining = {seconds};
        try {
            MinecraftServer.getSchedulerManager().buildTask(() -> {
                if (!player.isOnline() || player.isRemoved()) return;
                player.addHealth(hpPerSecond);
                remaining[0]--;
            }).delay(TaskSchedule.seconds(1)).repeat(TaskSchedule.seconds(1)).schedule();
        } catch (RuntimeException ignored) {
        }
    }

    public static void applyBonuses(SkyblockPlayer player, SlayerState state) {
        if (player == null || state == null || player.getActiveProfileData() == null) return;
        Map<Stats, Double> bonuses = new EnumMap<>(Stats.class);
        for (SlayerType type : SlayerType.values()) {
            type.totalStatsForLevel(state.getLevel(type)).forEach((stat, amount) ->
                    bonuses.merge(stat, amount, Double::sum));
            int wisdom = type.combatWisdomForHighestTier(state.getHighestTier(type));
            if (wisdom > 0) bonuses.merge(Stats.COMBAT_WISDOM, (double) wisdom, Double::sum);
        }
        try {
            if (bonuses.isEmpty()) {
                player.clearEffect(BONUS_EFFECT);
            } else {
                player.applyEffect(BONUS_EFFECT, bonuses, BONUS_DURATION_SECONDS);
            }
        } catch (RuntimeException e) {
            LOGGER.warn("Failed to apply Slayer bonuses for {}: {}", player.getUuid(), e.getMessage());
        }
    }

    public static void refreshBonuses(SkyblockPlayer player) {
        applyBonuses(player, state(player));
    }

    // ------------------------------------------------------------------
    // Kill progress
    // ------------------------------------------------------------------

    public static void onKill(PlayerKillMobEvent event) {
        if (event == null || event.getPlayer() == null || event.getKilledMob() == null) return;
        SkyblockMobEntity mob = event.getKilledMob();
        if (mob instanceof SlayerBossEntity || mob instanceof SlayerMinion) return;
        SlayerType matched = classifyMob(mob);
        if (matched == null) return;

        SkyblockPlayer player = event.getPlayer();
        if (player.getActiveProfileData() == null) return;
        SlayerState state = state(player);
        SlayerState.ActiveQuest quest = state.getActiveQuest();
        if (quest == null || quest.getType() != matched || quest.isBossSpawned() || quest.isReady()) return;

        double xp = mob.combatXpReward();
        long gain = Math.max(1L, Math.round(xp > 0 ? xp : defaultMobXp(matched)));
        long updated = Math.min(quest.requiredCombatXp(), quest.getProgress() + gain);
        quest.setProgress(updated);
        quest.incrementKills();
        SlayerStorage.save(player.getUuid(), state);

        if (quest.isReady()) {
            player.sendMessage(text("<dark_purple><bold>SLAYER BOSS READY!"));
            player.sendMessage(text("<gray>Your boss can now be summoned with <yellow>/slayer summon<gray>!"));
            player.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 1f, 1.6f));
        }
        showQuestBar(player, quest);
    }

    private static long defaultMobXp(SlayerType type) {
        return switch (type) {
            case ZOMBIE -> 6;
            case SPIDER -> 9;
            case WOLF -> 16;
        };
    }

    public static SlayerType classifyMob(SkyblockMobEntity mob) {
        if (mob == null) return null;
        EntityType type = mob.getEntityType();
        String name = type.name().toUpperCase(Locale.ROOT);
        if (name.contains("ZOMBIE") || name.contains("DROWNED") || name.contains("HUSK")) {
            return SlayerType.ZOMBIE;
        }
        if (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER) {
            return SlayerType.SPIDER;
        }
        if (type == EntityType.WOLF) {
            return SlayerType.WOLF;
        }
        return null;
    }

    public static void showQuestBar(SkyblockPlayer player, SlayerState.ActiveQuest quest) {
        if (player == null || quest == null) return;
        long required = quest.requiredCombatXp();
        long progress = Math.min(required, quest.getProgress());
        String bar = quest.isReady()
                ? "<green>Slayer Quest <gray>| <gold><bold>BOSS READY! <yellow>/slayer summon"
                : "<dark_purple>" + quest.getType().displayName() + " <gray>| <aqua>" + progress + "/" + required
                + " Combat XP <gray>(" + quest.getKills() + " kills)";
        try {
            ActionBar.of(player.getUuid()).setAbsoluteOverride(bar, 60);
            player.sendActionBar(text(bar));
        } catch (RuntimeException ignored) {
        }
    }

    // ------------------------------------------------------------------
    // Quest target mob spawning (used by /slayer spawnmob and GUI)
    // ------------------------------------------------------------------

    public static int spawnTargetMobs(SkyblockPlayer player, SlayerType type, int count) {
        if (player == null || type == null) return 0;
        Instance instance = player.getInstance();
        if (instance == null) return 0;
        int amount = Math.clamp(count, 1, 10);
        int spawned = 0;
        for (int i = 0; i < amount; i++) {
            double angle = (Math.PI * 2.0 / amount) * i + Math.random() * 0.5;
            double radius = 2.5 + Math.random() * 1.5;
            Pos pos = player.getPosition().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            try {
                SkyblockMobEntity mob = createTargetMob(type);
                if (!instance.isChunkLoaded(pos)) instance.loadChunk(pos).join();
                mob.setInstance(instance, pos);
                spawned++;
            } catch (RuntimeException e) {
                LOGGER.warn("Failed to spawn Slayer quest mob: {}", e.getMessage());
            }
        }
        return spawned;
    }

    private static SkyblockMobEntity createTargetMob(SlayerType type) {
        return switch (type) {
            case ZOMBIE -> new GraveyardZombie();
            case SPIDER -> new SlayerSpider();
            case WOLF -> new SlayerWolf();
        };
    }

    public static String targetMobName(SlayerType type) {
        return switch (type) {
            case ZOMBIE -> "Zombies";
            case SPIDER -> "Spiders";
            case WOLF -> "Wolves";
        };
    }

    // ------------------------------------------------------------------
    // Admin helpers (testing / commands)
    // ------------------------------------------------------------------

    public static void adminGrantXp(SkyblockPlayer player, SlayerType type, long amount) {
        SlayerState state = state(player);
        int oldLevel = state.getLevel(type);
        state.setXp(type, state.getXp(type) + Math.max(0L, amount));
        int newLevel = state.getLevel(type);
        applyLevelUps(player, state, type, oldLevel, newLevel);
        applyBonuses(player, state);
        SlayerStorage.save(player.getUuid(), state);
        player.sendMessage(text("<green>Granted <yellow>" + amount + " <green>" + type.displayName()
                + " XP <gray>(Level " + type.romanLevel(newLevel) + "<gray>)"));
    }

    public static void adminSetTier(SlayerType type, SkyblockPlayer player, int tier) {
        SlayerState state = state(player);
        state.setHighestTier(type, tier);
        if (tier >= 5) {
            state.setXp(type, Math.max(state.getXp(type), type.xpForLevel(7)));
        }
        applyBonuses(player, state);
        SlayerStorage.save(player.getUuid(), state);
        player.sendMessage(text("<green>Set " + type.displayName() + " highest cleared tier to <yellow>" + tier + "<green>."));
    }

    public static void adminUnlockAll(SkyblockPlayer player) {
        SlayerState state = state(player);
        for (SlayerType type : SlayerType.values()) {
            state.setHighestTier(type, 5);
            state.setXp(type, Math.max(state.getXp(type), type.xpForLevel(9)));
        }
        ProfilePlayer profile = player.getActiveProfileData();
        if (profile != null && profile.skillData != null) {
            profile.skillData.setRawXp(SkillType.COMBAT, Math.max(profile.skillData.getRawXp(SkillType.COMBAT), 10_000_000.0));
        }
        applyBonuses(player, state);
        SlayerStorage.save(player.getUuid(), state);
        player.sendMessage(text("<green>Unlocked all Slayer lines/tiers to Tier V and Slayer IX (Combat 25+)."));
    }

    public static void adminProgress(SkyblockPlayer player, long amount) {
        SlayerState state = state(player);
        SlayerState.ActiveQuest quest = state.getActiveQuest();
        if (quest == null || quest.isBossSpawned()) {
            player.sendMessage(text("<red>No active non-boss Slayer Quest."));
            return;
        }
        quest.setProgress(Math.min(quest.requiredCombatXp(), quest.getProgress() + Math.max(1L, amount)));
        quest.setKills(quest.getKills() + 1);
        SlayerStorage.save(player.getUuid(), state);
        showQuestBar(player, quest);
        if (quest.isReady()) {
            player.sendMessage(text("<dark_purple><bold>SLAYER BOSS READY! <gray>Use <yellow>/slayer summon"));
        }
    }

    public static void adminReset(SkyblockPlayer player) {
        SlayerBossEntity boss = ACTIVE_BOSSES.remove(player.getUuid());
        if (boss != null) {
            boss.markResolved();
            boss.remove();
        }
        SlayerState state = new SlayerState();
        STATES.put(player.getUuid(), state);
        SlayerStorage.save(player.getUuid(), state);
        SlayerManager.applyBonuses(player, state);
        player.sendMessage(text("<green>Slayer progress reset."));
    }

    private static SkyblockPlayer findPlayer(UUID uuid) {
        if (uuid == null) return null;
        for (Player online : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
            if (online instanceof SkyblockPlayer player && player.getUuid().equals(uuid)) return player;
        }
        return null;
    }
}
