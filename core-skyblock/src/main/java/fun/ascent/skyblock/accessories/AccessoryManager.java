package fun.ascent.skyblock.accessories;

import fun.ascent.database.PlayerRepository;
import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.stats.Stats;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.inventory.PlayerInventory;
import net.minestom.server.item.ItemStack;
import net.minestom.server.potion.Potion;
import net.minestom.server.potion.PotionEffect;
import net.minestom.server.timer.Task;
import net.minestom.server.timer.TaskSchedule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Core Hypixel-style Accessory Bag + Talisman manager.
 *
 * <p>Accessories (talismans, rings, artifacts, charms) work while stored in
 * the Accessory Bag or carried in the player's inventory. Within one upgrade
 * family only the highest tier is active (matching Hypixel). All active stat
 * bonuses are pushed through {@code SkyblockPlayer.applyEffect("accessories", ...)}
 * so the existing stat pipeline, ActionBar and menus pick them up immediately.</p>
 *
 * <p>Persistence lives in {@link PlayerRepository} under
 * {@code skyblock.accessories} (list of item ids) and
 * {@code skyblock.accessory_bag_tier} (integer tier, default 0 = 3 slots).</p>
 */
public final class AccessoryManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(AccessoryManager.class);

    public static final String EFFECT_ID = "accessories";
    /** 30 days: accessories are permanent, but applyEffect requires a duration. */
    public static final int EFFECT_DURATION_SECONDS = 30 * 24 * 60 * 60;
    public static final String FIELD_ACCESSORIES = "skyblock.accessories";
    public static final String FIELD_BAG_TIER = "skyblock.accessory_bag_tier";

    private static final int NIGHT_VISION_DURATION_TICKS = 20 * 60 * 10;
    private static final int NIGHT_VISION_REFRESH_SECONDS = 15;

    private static final Map<UUID, BagState> STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> SUMMONED_BATS = new ConcurrentHashMap<>();
    private static final Set<UUID> NIGHT_VISION_GRANTED = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Task> NIGHT_VISION_TASKS = new ConcurrentHashMap<>();

    private AccessoryManager() {
    }

    /** Mutable in-memory view of one player's bag; persisted on every mutation. */
    public static final class BagState {
        private int tier;
        private final List<String> accessories;

        private BagState(int tier, List<String> accessories) {
            this.tier = tier;
            this.accessories = accessories;
        }

        public int tier() {
            return tier;
        }

        public List<String> accessories() {
            return Collections.unmodifiableList(accessories);
        }
    }

    // ------------------------------------------------------------------
    // Persistence / cache
    // ------------------------------------------------------------------

    private static BagState loadState(UUID uuid) {
        int tier = 0;
        List<String> ids = new ArrayList<>();
        try {
            Object rawTier = PlayerRepository.getField(uuid, FIELD_BAG_TIER, null);
            if (rawTier instanceof Number number) {
                tier = AccessoryBagTier.fromTier(number.intValue()).tier();
            } else if (rawTier instanceof String str) {
                try {
                    tier = AccessoryBagTier.fromTier(Integer.parseInt(str.trim())).tier();
                } catch (NumberFormatException ignored) {
                }
            }
            Object rawList = PlayerRepository.getField(uuid, FIELD_ACCESSORIES, null);
            if (rawList instanceof Collection<?> collection) {
                for (Object element : collection) {
                    if (!(element instanceof String raw)) continue;
                    Accessory accessory = AccessoryRegistry.get(raw);
                    if (accessory != null && !ids.contains(accessory.itemId())) {
                        ids.add(accessory.itemId());
                    }
                }
            }
        } catch (Throwable t) {
            LOGGER.debug("Accessory bag could not be loaded from repository for {}: {}", uuid, t.toString());
        }
        return new BagState(tier, ids);
    }

    private static BagState state(UUID uuid) {
        if (uuid == null) return new BagState(0, new ArrayList<>());
        return STATES.computeIfAbsent(uuid, AccessoryManager::loadState);
    }

    private static void save(UUID uuid, BagState state) {
        if (uuid == null || state == null) return;
        try {
            Map<String, Object> fields = new LinkedHashMap<>();
            fields.put(FIELD_ACCESSORIES, new ArrayList<>(state.accessories));
            fields.put(FIELD_BAG_TIER, state.tier);
            PlayerRepository.setFields(uuid, fields);
        } catch (Throwable t) {
            LOGGER.warn("Failed to persist accessory bag for {}: {}", uuid, t.toString());
        }
    }

    /** Drops the cached bag so the next access reloads from the repository. */
    public static void clearCache(UUID uuid) {
        if (uuid != null) STATES.remove(uuid);
    }

    /** Reloads the cached bag from the repository immediately. */
    public static BagState reload(UUID uuid) {
        if (uuid == null) return new BagState(0, new ArrayList<>());
        STATES.remove(uuid);
        return state(uuid);
    }

    /** Returns the active (capacity-limited) bag ids for effects/Accessory Power. */
    private static List<String> activeBagIds(UUID uuid) {
        BagState st = state(uuid);
        int slots = AccessoryBagTier.fromTier(st.tier).slots();
        if (st.accessories.size() <= slots) return new ArrayList<>(st.accessories);
        return new ArrayList<>(st.accessories.subList(0, slots));
    }

    // ------------------------------------------------------------------
    // UUID API (persistence + pure-ish queries; used by probes & commands)
    // ------------------------------------------------------------------

    public static int getTier(UUID uuid) {
        return state(uuid).tier;
    }

    public static AccessoryBagTier getTierEnum(UUID uuid) {
        return AccessoryBagTier.fromTier(state(uuid).tier);
    }

    public static int getBagSlots(UUID uuid) {
        return getTierEnum(uuid).slots();
    }

    /** All stored bag ids in slot order (unmodifiable copy). */
    public static List<String> getBagIds(UUID uuid) {
        return Collections.unmodifiableList(new ArrayList<>(state(uuid).accessories));
    }

    public static int getUsedSlots(UUID uuid) {
        return state(uuid).accessories.size();
    }

    public static boolean hasInBag(UUID uuid, String itemId) {
        Accessory accessory = AccessoryRegistry.get(itemId);
        return accessory != null && state(uuid).accessories.contains(accessory.itemId());
    }

    public static boolean addToBag(UUID uuid, String itemId) {
        Accessory accessory = AccessoryRegistry.get(itemId);
        if (accessory == null || uuid == null) return false;
        BagState st = state(uuid);
        int slots = AccessoryBagTier.fromTier(st.tier).slots();
        if (st.accessories.size() >= slots) return false;
        if (st.accessories.contains(accessory.itemId())) return false;
        st.accessories.add(accessory.itemId());
        save(uuid, st);
        return true;
    }

    public static String removeFromBagAt(UUID uuid, int index) {
        if (uuid == null) return null;
        BagState st = state(uuid);
        if (index < 0 || index >= st.accessories.size()) return null;
        String removed = st.accessories.remove(index);
        save(uuid, st);
        return removed;
    }

    public static boolean setTier(UUID uuid, int tier) {
        if (uuid == null) return false;
        BagState st = state(uuid);
        int clamped = AccessoryBagTier.fromTier(tier).tier();
        boolean changed = st.tier != clamped;
        st.tier = clamped;
        save(uuid, st);
        return changed;
    }

    /** Accessory Power from the accessories actually stored in the bag. */
    public static int getAccessoryPower(UUID uuid) {
        return computeAccessoryPower(activeBagIds(uuid));
    }

    // ------------------------------------------------------------------
    // Player API
    // ------------------------------------------------------------------

    public static AccessoryBagTier getTier(SkyblockPlayer player) {
        return player == null ? AccessoryBagTier.SMALL : getTierEnum(player.getUuid());
    }

    public static int getBagSlots(SkyblockPlayer player) {
        return getTier(player).slots();
    }

    public static List<String> getBagIds(SkyblockPlayer player) {
        return player == null ? List.of() : getBagIds(player.getUuid());
    }

    public static int getUsedSlots(SkyblockPlayer player) {
        return player == null ? 0 : getUsedSlots(player.getUuid());
    }

    public static boolean addToBag(SkyblockPlayer player, String itemId) {
        if (player == null) return false;
        boolean added = addToBag(player.getUuid(), itemId);
        if (added) reapply(player);
        return added;
    }

    public static String removeFromBagAt(SkyblockPlayer player, int index) {
        if (player == null) return null;
        String removed = removeFromBagAt(player.getUuid(), index);
        if (removed != null) reapply(player);
        return removed;
    }

    public static boolean setTier(SkyblockPlayer player, int tier) {
        if (player == null) return false;
        boolean changed = setTier(player.getUuid(), tier);
        reapply(player);
        return changed;
    }

    /**
     * Attempts to buy the next Accessory Bag tier with coins.
     * Returns false when already at max tier or the player cannot afford it.
     */
    public static boolean upgradeTier(SkyblockPlayer player) {
        if (player == null) return false;
        AccessoryBagTier current = getTier(player);
        AccessoryBagTier next = current.next();
        if (next == null) return false;
        double cost = current.costToNext();
        if (player.getCoins() + 1e-6 < cost) return false;
        if (cost > 0) player.removeCoins(cost);
        setTier(player, next.tier());
        return true;
    }

    // ------------------------------------------------------------------
    // Bonus computation
    // ------------------------------------------------------------------

    /**
     * Collapses carried accessory ids into one active accessory per family,
     * keeping the highest tier (Hypixel rule: only the highest of a line counts).
     */
    public static List<Accessory> activeAccessories(Collection<String> carriedIds) {
        if (carriedIds == null || carriedIds.isEmpty()) return List.of();
        Map<String, Accessory> bestByFamily = new LinkedHashMap<>();
        for (String rawId : carriedIds) {
            Accessory accessory = AccessoryRegistry.get(rawId);
            if (accessory == null) continue;
            Accessory current = bestByFamily.get(accessory.family());
            if (current == null || accessory.familyTier() > current.familyTier()) {
                bestByFamily.put(accessory.family(), accessory);
            }
        }
        return List.copyOf(bestByFamily.values());
    }

    /**
     * Computes all stat bonuses from a set of carried accessory ids
     * (bag + inventory combined) and a summoned bat count for Bat Person.
     */
    public static Map<Stats, Double> computeBonuses(Collection<String> carriedIds, int summonedBats) {
        Map<Stats, Double> bonuses = new EnumMap<>(Stats.class);
        int bats = Math.max(0, summonedBats);
        for (Accessory accessory : activeAccessories(carriedIds)) {
            for (Map.Entry<Stats, Double> entry : accessory.stats().entrySet()) {
                bonuses.merge(entry.getKey(), entry.getValue(), Double::sum);
            }
            if (accessory.effect() == AccessoryEffect.BAT_PERSON && bats > 0) {
                double perBat = accessory.effectValue() > 0 ? accessory.effectValue() : 2.0;
                double amount = perBat * bats;
                bonuses.merge(Stats.DEFENSE, amount, Double::sum);
                bonuses.merge(Stats.STRENGTH, amount, Double::sum);
                bonuses.merge(Stats.INTELLIGENCE, amount, Double::sum);
            }
        }
        return bonuses;
    }

    /** Accessory Power (formerly Magical Power) from the highest tier of each bag family. */
    public static int computeAccessoryPower(Collection<String> bagIds) {
        int total = 0;
        for (Accessory accessory : activeAccessories(bagIds)) {
            total += accessory.accessoryPower();
        }
        return total;
    }

    /** Active stat bonuses for the player's Accessory Bag + carried inventory. */
    public static Map<Stats, Double> computeBonuses(SkyblockPlayer player) {
        if (player == null) return new EnumMap<>(Stats.class);
        return computeBonuses(carriedIds(player), getSummonedBats(player));
    }

    /** Bag-only Accessory Power (inventory accessories grant effects but no Accessory Power). */
    public static int getAccessoryPower(SkyblockPlayer player) {
        return player == null ? 0 : getAccessoryPower(player.getUuid());
    }

    // ------------------------------------------------------------------
    // Special effect helpers (for join, combat, listeners, GUIs)
    // ------------------------------------------------------------------

    public static double computeUndeadDamageReduction(Collection<String> carriedIds) {
        double value = 0.0;
        for (Accessory accessory : activeAccessories(carriedIds)) {
            if (accessory.effect() == AccessoryEffect.UNDEAD_DAMAGE_REDUCTION) {
                value = Math.max(value, accessory.effectValue());
            }
        }
        return value;
    }

    public static int computeIntimidationLevel(Collection<String> carriedIds) {
        int level = 0;
        for (Accessory accessory : activeAccessories(carriedIds)) {
            if (accessory.effect() == AccessoryEffect.INTIMIDATION) {
                level = Math.max(level, (int) Math.round(accessory.effectValue()));
            }
        }
        return level;
    }

    public static boolean hasEffect(Collection<String> carriedIds, AccessoryEffect effect) {
        if (effect == null || effect == AccessoryEffect.NONE) return false;
        for (Accessory accessory : activeAccessories(carriedIds)) {
            if (accessory.effect() == effect) return true;
        }
        return false;
    }

    public static List<Accessory> getActiveAccessories(SkyblockPlayer player) {
        if (player == null) return List.of();
        return activeAccessories(carriedIds(player));
    }

    public static double getUndeadDamageReduction(SkyblockPlayer player) {
        if (player == null) return 0.0;
        return computeUndeadDamageReduction(carriedIds(player));
    }

    /** Convenience for combat listeners: applies the Undead damage reduction. */
    public static double reduceUndeadDamage(SkyblockPlayer player, double damage) {
        if (damage <= 0) return damage;
        double reduction = getUndeadDamageReduction(player);
        if (reduction <= 0) return damage;
        return damage * (1.0 - Math.min(100.0, reduction) / 100.0);
    }

    public static int getIntimidationLevel(SkyblockPlayer player) {
        if (player == null) return 0;
        return computeIntimidationLevel(carriedIds(player));
    }

    /** True when the player's Intimidation accessory makes mobs of that level ignore them. */
    public static boolean shouldIgnoreMob(SkyblockPlayer player, int mobLevel) {
        int max = getIntimidationLevel(player);
        return max > 0 && mobLevel <= max;
    }

    public static boolean hasFireImmunity(SkyblockPlayer player) {
        return player != null && hasEffect(carriedIds(player), AccessoryEffect.FIRE_IMMUNITY);
    }

    public static boolean hasLavaImmunity(SkyblockPlayer player) {
        return player != null && hasEffect(carriedIds(player), AccessoryEffect.LAVA_IMMUNITY);
    }

    public static boolean hasNightVisionCharm(SkyblockPlayer player) {
        return player != null && hasEffect(carriedIds(player), AccessoryEffect.NIGHT_VISION);
    }

    public static int getSummonedBats(SkyblockPlayer player) {
        if (player == null) return 0;
        return SUMMONED_BATS.getOrDefault(player.getUuid(), 0);
    }

    /** Hook for Bat Pet / Spirit Sceptre / Witch Mask systems to report summoned bats. */
    public static void setSummonedBats(SkyblockPlayer player, int count) {
        if (player == null) return;
        int clamped = Math.max(0, count);
        Integer previous = SUMMONED_BATS.put(player.getUuid(), clamped);
        if (previous == null ? clamped > 0 : previous != clamped) {
            reapply(player);
        }
    }

    // ------------------------------------------------------------------
    // Applying effects
    // ------------------------------------------------------------------

    /**
     * Recomputes and applies all accessory bonuses via the shared
     * {@code statEffects} pipeline. Safe to call on join and on every change.
     */
    public static void reapply(SkyblockPlayer player) {
        if (player == null) return;
        try {
            Map<Stats, Double> bonuses = computeBonuses(player);
            player.applyEffect(EFFECT_ID, bonuses, EFFECT_DURATION_SECONDS);
        } catch (Throwable t) {
            LOGGER.warn("Failed to apply accessory bonuses for {}: {}", player.getUuid(), t.toString());
        }
        try {
            syncNightVision(player);
        } catch (Throwable t) {
            LOGGER.debug("Failed to sync Night Vision Charm for {}: {}", player.getUuid(), t.toString());
        }
    }

    private static List<String> carriedIds(SkyblockPlayer player) {
        Set<String> ids = new LinkedHashSet<>(activeBagIds(player.getUuid()));
        ids.addAll(scanInventory(player));
        return new ArrayList<>(ids);
    }

    private static List<String> scanInventory(SkyblockPlayer player) {
        List<String> ids = new ArrayList<>();
        PlayerInventory inventory = player.getInventory();
        if (inventory == null) return ids;
        ItemStack[] stacks = inventory.getItemStacks();
        int heldSlot = player.getHeldSlot();
        for (int i = 0; i < stacks.length; i++) {
            // The held item's own stats are already added by SkyblockPlayer; skip it
            // here so stat accessories never double count while held in main hand.
            if (i == heldSlot) continue;
            ItemStack stack = stacks[i];
            if (stack == null || stack.isAir()) continue;
            String id = ItemNBT.getItemId(stack);
            if (id != null && AccessoryRegistry.get(id) != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    private static void syncNightVision(SkyblockPlayer player) {
        UUID uuid = player.getUuid();
        boolean shouldGrant = hasNightVisionCharm(player);
        if (!shouldGrant) {
            Task task = NIGHT_VISION_TASKS.remove(uuid);
            if (task != null) {
                try {
                    task.cancel();
                } catch (Exception ignored) {
                }
            }
            if (NIGHT_VISION_GRANTED.remove(uuid)) {
                try {
                    if (!player.isGodPotionActive()) {
                        PotionEffect effect = nightVisionEffect();
                        if (effect != null) player.removeEffect(effect);
                    }
                } catch (Throwable ignored) {
                }
            }
            return;
        }

        applyNightVisionNow(player);
        if (NIGHT_VISION_TASKS.containsKey(uuid)) return;
        try {
            Task task = MinecraftServer.getSchedulerManager().buildTask(() -> {
                try {
                    if (!player.isOnline()) {
                        cancelNightVisionTask(uuid);
                        NIGHT_VISION_GRANTED.remove(uuid);
                        return;
                    }
                    if (!hasNightVisionCharm(player)) {
                        syncNightVision(player);
                        return;
                    }
                    applyNightVisionNow(player);
                } catch (Throwable ignored) {
                }
            }).delay(TaskSchedule.seconds(NIGHT_VISION_REFRESH_SECONDS))
                    .repeat(TaskSchedule.seconds(NIGHT_VISION_REFRESH_SECONDS))
                    .schedule();
            NIGHT_VISION_TASKS.put(uuid, task);
        } catch (Throwable ignored) {
            // Scheduler unavailable (headless probe): the one-shot effect is enough.
        }
    }

    private static void applyNightVisionNow(SkyblockPlayer player) {
        PotionEffect effect = nightVisionEffect();
        if (effect == null) return;
        player.addEffect(new Potion(effect, 0, NIGHT_VISION_DURATION_TICKS));
        NIGHT_VISION_GRANTED.add(player.getUuid());
    }

    private static void cancelNightVisionTask(UUID uuid) {
        Task task = NIGHT_VISION_TASKS.remove(uuid);
        if (task != null) {
            try {
                task.cancel();
            } catch (Exception ignored) {
            }
        }
    }

    private static PotionEffect nightVisionEffect() {
        PotionEffect effect = PotionEffect.fromKey("minecraft:night_vision");
        if (effect == null) effect = PotionEffect.fromKey("night_vision");
        return effect;
    }

    /** Cancels refresh tasks and drops cached state on disconnect. */
    public static void handleDisconnect(Player player) {
        if (player == null) return;
        UUID uuid = player.getUuid();
        cancelNightVisionTask(uuid);
        NIGHT_VISION_GRANTED.remove(uuid);
        SUMMONED_BATS.remove(uuid);
        STATES.remove(uuid);
    }
}
