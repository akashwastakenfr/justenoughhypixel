package fun.ascent.common.redis;

import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;

import java.time.Duration;

public final class RedisManager {

    /** Redis key prefix for all server ping entries. */
    public static final String SERVERS_KEY_PREFIX = "ascent:servers:";

    /** TTL for each ping key — slightly more than the 1s ping interval. */
    public static final int PING_TTL_SECONDS = 5;

    private static RedisManager instance;

    private final JedisPool pool;

    private RedisManager(RedisConfig config) {
        JedisPoolConfig poolConfig = new JedisPoolConfig();
        // Friend and party queue workers each hold a blocking BRPOP connection.
        // They run inside the proxy JVM now, so the pool needs to cover all of
        // them at once instead of assuming one process per service.
        poolConfig.setMaxTotal(64);
        poolConfig.setMaxIdle(16);
        poolConfig.setMinIdle(2);
        poolConfig.setTestOnBorrow(true);
        poolConfig.setMaxWait(Duration.ofSeconds(5));

        if (config.password() != null) {
            this.pool = new JedisPool(poolConfig, config.host(), config.port(), 5000, config.password());
        } else {
            this.pool = new JedisPool(poolConfig, config.host(), config.port(), 5000);
        }
    }

    /**
     * Initialise the global instance. Call once per JVM.
     */
    public static void connect(RedisConfig config) {
        if (instance != null) {
            throw new IllegalStateException("RedisManager already initialised");
        }
        instance = new RedisManager(config);
    }

    public static boolean isInitialized() {
        return instance != null;
    }

    public static RedisManager get() {
        if (instance == null) {
            throw new IllegalStateException("RedisManager not initialised");
        }
        return instance;
    }

    /** Borrows a Jedis connection from the pool. Always use in try-with-resources. */
    public Jedis getResource() {
        return pool.getResource();
    }

    public void setSavingLock(String profileId) {
        try (Jedis jedis = getResource()) {
            jedis.setex("ascent:saving:" + profileId, 10, "true");
        }
    }

    public boolean isSaving(String profileId) {
        try (Jedis jedis = getResource()) {
            return jedis.exists("ascent:saving:" + profileId);
        }
    }

    public void clearSavingLock(String profileId) {
        try (Jedis jedis = getResource()) {
            jedis.del("ascent:saving:" + profileId);
        }
    }

    public void setTransferTarget(String playerUuid, String targetServerType) {
        try (Jedis jedis = getResource()) {
            jedis.setex("ascent:transfer:" + playerUuid, 10, targetServerType);
        }
    }

    public String getTransferTarget(String playerUuid) {
        try (Jedis jedis = getResource()) {
            return jedis.get("ascent:transfer:" + playerUuid);
        }
    }

    public void clearTransferTarget(String playerUuid) {
        try (Jedis jedis = getResource()) {
            jedis.del("ascent:transfer:" + playerUuid);
        }
    }

    public void setPendingDungeonFloor(String playerUuid, String floor) {
        try (Jedis jedis = getResource()) {
            jedis.setex("ascent:dungeon:floor:" + playerUuid, 300, floor);
        }
    }

    public String getPendingDungeonFloor(String playerUuid) {
        try (Jedis jedis = getResource()) {
            return jedis.get("ascent:dungeon:floor:" + playerUuid);
        }
    }

    public void clearPendingDungeonFloor(String playerUuid) {
        try (Jedis jedis = getResource()) {
            jedis.del("ascent:dungeon:floor:" + playerUuid);
        }
    }

    public void close() {
        pool.close();
    }
}
