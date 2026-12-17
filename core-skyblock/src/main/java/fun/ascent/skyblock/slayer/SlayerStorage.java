package fun.ascent.skyblock.slayer;

import fun.ascent.database.PlayerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Slayer persistence under {@code skyblock.slayer.*} in {@link PlayerRepository}.
 * Each mutation writes a single batched set of dot-notation fields.
 */
public final class SlayerStorage {

    private static final Logger LOGGER = LoggerFactory.getLogger(SlayerStorage.class);
    public static final String PREFIX = "skyblock.slayer.";

    private SlayerStorage() {
    }

    public static SlayerState load(UUID playerId) {
        SlayerState state = new SlayerState();
        if (playerId == null) return state;
        for (SlayerType type : SlayerType.values()) {
            state.setXp(type, readLong(playerId, xpPath(type), 0L));
            state.setHighestTier(type, readInt(playerId, tierPath(type), 0));
        }

        String activeType = readString(playerId, "skyblock.slayer.active.type", null);
        SlayerType type = SlayerType.parse(activeType);
        if (type != null) {
            int tier = readInt(playerId, "skyblock.slayer.active.tier", 0);
            if (tier >= 1 && tier <= SlayerType.MAX_TIER) {
                long progress = Math.min(readLong(playerId, "skyblock.slayer.active.progress", 0L),
                        type.tier(tier).requiredCombatXp());
                int kills = readInt(playerId, "skyblock.slayer.active.kills", 0);
                long startedAt = readLong(playerId, "skyblock.slayer.active.startedAt", 0L);
                state.setActiveQuest(new SlayerState.ActiveQuest(type, tier, progress, kills, startedAt));
            }
        }
        return state;
    }

    public static boolean save(UUID playerId, SlayerState state) {
        if (playerId == null || state == null) return false;
        Map<String, Object> fields = new LinkedHashMap<>();
        for (SlayerType type : SlayerType.values()) {
            fields.put(xpPath(type), state.getXp(type));
            fields.put(tierPath(type), state.getHighestTier(type));
        }

        SlayerState.ActiveQuest active = state.getActiveQuest();
        if (active == null) {
            fields.put("skyblock.slayer.active.type", "");
            fields.put("skyblock.slayer.active.tier", 0);
            fields.put("skyblock.slayer.active.progress", 0L);
            fields.put("skyblock.slayer.active.kills", 0);
            fields.put("skyblock.slayer.active.startedAt", 0L);
        } else {
            fields.put("skyblock.slayer.active.type", active.getType().id());
            fields.put("skyblock.slayer.active.tier", active.getTier());
            fields.put("skyblock.slayer.active.progress", active.getProgress());
            fields.put("skyblock.slayer.active.kills", active.getKills());
            fields.put("skyblock.slayer.active.startedAt", active.getStartedAt());
        }

        try {
            PlayerRepository.setFields(playerId, fields);
            return true;
        } catch (RuntimeException e) {
            LOGGER.warn("Failed to persist Slayer data for {}: {}", playerId, e.getMessage());
            return false;
        }
    }

    private static String xpPath(SlayerType type) {
        return PREFIX + type.id() + ".xp";
    }

    private static String tierPath(SlayerType type) {
        return PREFIX + type.id() + ".highestTier";
    }

    private static long readLong(UUID playerId, String path, long fallback) {
        try {
            Object value = PlayerRepository.getField(playerId, path, fallback);
            return value instanceof Number number ? number.longValue() : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static int readInt(UUID playerId, String path, int fallback) {
        try {
            Object value = PlayerRepository.getField(playerId, path, fallback);
            return value instanceof Number number ? number.intValue() : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static String readString(UUID playerId, String path, String fallback) {
        try {
            Object value = PlayerRepository.getField(playerId, path, fallback);
            return value instanceof String text ? text : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
