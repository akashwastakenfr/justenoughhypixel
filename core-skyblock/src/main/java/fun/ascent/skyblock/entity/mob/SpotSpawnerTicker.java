package fun.ascent.skyblock.entity.mob;

import fun.ascent.database.Database;
import fun.ascent.skyblock.entity.mob.impl.SpotSpawner;
import fun.ascent.skyblock.world.WorldHandler;
import fun.ascent.skyblock.world.region.Region;
import fun.ascent.skyblock.world.region.RegionManager;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.block.Block;
import net.minestom.server.timer.TaskSchedule;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class SpotSpawnerTicker {
    private static final Logger LOGGER = LoggerFactory.getLogger(SpotSpawnerTicker.class);

    private static final Map<Class<?>, MobSpotData> mobSpotMap = new ConcurrentHashMap<>();
    private static boolean initialized = false;

    public static void start() {
        LOGGER.info("Starting Spot Spawner Ticker...");
        MinecraftServer.getSchedulerManager().submitTask(() -> {
            try {
                InstanceContainer world = WorldHandler.getLobby();
                if (world == null) {
                    return TaskSchedule.seconds(10);
                }
                if (world.getPlayers().isEmpty()) {
                    return TaskSchedule.seconds(10);
                }

                if (!initialized) {
                    initialize(world);
                }

                long now = System.currentTimeMillis();

                for (MobSpotData data : mobSpotMap.values()) {
                    try {
                        tickMobType(data, world, now);
                    } catch (Throwable t) {
                        LOGGER.error("Error ticking spot spawner for {}",
                                data.entry.getPrototype().displayName(), t);
                    }
                }
            } catch (Throwable t) {
                LOGGER.error("Fatal error in SpotSpawnerTicker background task!", t);
            }

            return TaskSchedule.seconds(1);
        });
    }

    private static synchronized void initialize(InstanceContainer world) {
        if (initialized) return;

        for (EntityRegistry entry : EntityRegistry.getSpotSpawners()) {
            SpotSpawner spawner = (SpotSpawner) entry.getPrototype();
            SpotSpawner.SpotConfig config = spawner.spotConfig();

            List<MobSpawnSpot> spots = loadSpotsFromMongo(config.collectionName());
            if (spots.isEmpty()) {
                spots = generateDefaultSpots(config.collectionName(), world);
            }

            MobSpotData data = new MobSpotData(entry, config, spots);
            mobSpotMap.put(entry.getPrototype().getClass(), data);

            LOGGER.info("Registered spot spawner for '{}' with {} spots from collection '{}'.",
                    entry.getPrototype().displayName(), spots.size(), config.collectionName());
        }

        initialized = true;
    }

    private static List<MobSpawnSpot> generateDefaultSpots(String collectionName, InstanceContainer world) {
        String regionId;
        int count;
        int minY;
        int maxY;
        switch (collectionName) {
            case "graveyard_zombie_spots" -> { regionId = "graveyard"; count = 18; minY = 60; maxY = 88; }
            case "graveyard_zombie_villager_spots" -> { regionId = "graveyard"; count = 5; minY = 60; maxY = 88; }
            case "crypt_spawn_spots" -> { regionId = "crypts"; count = 12; minY = 38; maxY = 68; }
            default -> { return new ArrayList<>(); }
        }

        Region region = RegionManager.getRegion(regionId);
        if (region == null || world == null) return new ArrayList<>();

        List<Integer> bounds = region.getBounds();
        int minX = bounds.get(0) + 2;
        int maxX = bounds.get(1) - 2;
        int minZ = bounds.get(4) + 2;
        int maxZ = bounds.get(5) - 2;
        if (maxX <= minX || maxZ <= minZ) return new ArrayList<>();

        Random random = new Random(collectionName.hashCode());
        List<MobSpawnSpot> spots = new ArrayList<>();
        Set<String> used = new HashSet<>();
        int attempts = 0;
        int maxAttempts = count * 80;
        while (spots.size() < count && attempts < maxAttempts) {
            attempts++;
            int x = minX + random.nextInt(maxX - minX + 1);
            int z = minZ + random.nextInt(maxZ - minZ + 1);
            try {
                world.loadChunk(new Pos(x, minY, z)).join();
            } catch (Exception ignored) {
                continue;
            }

            int surfaceY = -1;
            Block surface = null;
            for (int y = maxY; y >= minY; y--) {
                Block block = world.getBlock(x, y, z);
                if (!block.isAir()) {
                    surface = block;
                    surfaceY = y;
                    break;
                }
            }
            if (surface == null) continue;

            String name = surface.name().toLowerCase(Locale.ROOT);
            if (name.contains("water") || name.contains("lava") || name.contains("leaves")
                    || name.contains("log") || name.contains("wood") || name.contains("plank")) {
                continue;
            }
            if (!surface.isSolid()) continue;
            if (!world.getBlock(x, surfaceY + 1, z).isAir()
                    || !world.getBlock(x, surfaceY + 2, z).isAir()) {
                continue;
            }
            if (!used.add(x + "," + surfaceY + "," + z)) continue;
            spots.add(new MobSpawnSpot(new Pos(x + 0.5, surfaceY + 1, z + 0.5)));
        }
        if (!spots.isEmpty()) {
            LOGGER.info("Generated {} default spawn spots for collection '{}'", spots.size(), collectionName);
        }
        return spots;
    }

    private static void tickMobType(MobSpotData data, InstanceContainer world, long now) {
        for (MobSpawnSpot spot : data.spots) {
            try {
                List<SkyblockMobEntity> active = spot.getActiveEntities();
                int max = data.config.maxPerSpot();

                if (active.size() < max) {
                    if (spot.getNextSpawnTime() == 0) {
                        long delayMs = data.config.spawnDelaySeconds() * 1000L;
                        spot.setNextSpawnTime(now + delayMs);
                        LOGGER.info("Spot at Pos({}, {}, {}) for {} is underpopulated ({}/{}). Queued spawn in {}s.",
                                spot.getPosition().blockX(), spot.getPosition().blockY(), spot.getPosition().blockZ(),
                                data.entry.getPrototype().displayName(), active.size(), max, data.config.spawnDelaySeconds());
                    } else if (now >= spot.getNextSpawnTime()) {
                        SkyblockMobEntity mob = data.entry.spawn();

                        Pos pos = spot.getPosition();
                        if (!world.isChunkLoaded(pos)) {
                            world.loadChunk(pos).join();
                        }

                        mob.setInstance(world, pos);
                        active.add(mob);

                        spot.setNextSpawnTime(0);

                        LOGGER.info("Spot Spawner: Spawned {} at Pos({}, {}, {})",
                                mob.displayName(), pos.blockX(), pos.blockY(), pos.blockZ());
                    }
                } else {
                    if (spot.getNextSpawnTime() != 0) {
                        spot.setNextSpawnTime(0);
                    }
                }
            } catch (Throwable t) {
                LOGGER.error("Error ticking spot at {} for {}",
                        spot.getPosition(), data.entry.getPrototype().displayName(), t);
            }
        }
    }

    private static List<MobSpawnSpot> loadSpotsFromMongo(String collectionName) {
        List<MobSpawnSpot> spots = new ArrayList<>();
        try {
            for (Document doc : Database.all(collectionName)) {
                double x = doc.getDouble("x");
                double y = doc.getDouble("y");
                double z = doc.getDouble("z");
                spots.add(new MobSpawnSpot(new Pos(x, y, z)));
            }
        } catch (Throwable t) {
            LOGGER.error("Failed to load spawn spots from SQLite collection '{}'!", collectionName, t);
        }
        return spots;
    }

    // --- Public API for commands ---

    public static void addSpot(Class<? extends SkyblockMobEntity> mobClass, Pos pos) {
        MobSpotData data = mobSpotMap.get(mobClass);
        if (data == null) {
            LOGGER.warn("Cannot add spot — no SpotSpawner registered for class {}", mobClass.getSimpleName());
            return;
        }
        try {
            String id = java.util.UUID.randomUUID().toString();
            Document doc = new Document("_id", id)
                    .append("x", pos.x())
                    .append("y", pos.y())
                    .append("z", pos.z());
            Database.put(data.config.collectionName(), id, doc);

            data.spots.add(new MobSpawnSpot(pos));
            LOGGER.info("Added spawn spot for '{}' at Pos({}, {}, {})",
                    data.entry.getPrototype().displayName(), pos.blockX(), pos.blockY(), pos.blockZ());
        } catch (Throwable t) {
            LOGGER.error("Failed to add spawn spot to SQLite!", t);
        }
    }

    public static List<MobSpawnSpot> getSpots(Class<? extends SkyblockMobEntity> mobClass) {
        MobSpotData data = mobSpotMap.get(mobClass);
        if (data == null) return List.of();
        return data.spots;
    }

    public static void clearSpots(Class<? extends SkyblockMobEntity> mobClass) {
        MobSpotData data = mobSpotMap.get(mobClass);
        if (data == null) return;
        try {
            Database.deleteAll(data.config.collectionName());

            // Remove all active mobs from spots before clearing
            for (MobSpawnSpot spot : data.spots) {
                for (SkyblockMobEntity mob : spot.getActiveEntities()) {
                    mob.remove();
                }
            }
            data.spots.clear();
            LOGGER.info("Cleared all spawn spots for '{}'.", data.entry.getPrototype().displayName());
        } catch (Throwable t) {
            LOGGER.error("Failed to clear spawn spots from SQLite!", t);
        }
    }

    // --- Inner classes ---

    private static class MobSpotData {
        final EntityRegistry entry;
        final SpotSpawner.SpotConfig config;
        final List<MobSpawnSpot> spots;

        MobSpotData(EntityRegistry entry, SpotSpawner.SpotConfig config, List<MobSpawnSpot> spots) {
            this.entry = entry;
            this.config = config;
            this.spots = new CopyOnWriteArrayList<>(spots);
        }
    }

    public static class MobSpawnSpot {
        private final Pos position;
        private final List<SkyblockMobEntity> activeEntities = new CopyOnWriteArrayList<>();
        private long nextSpawnTime = 0;

        public MobSpawnSpot(Pos position) {
            this.position = position;
            this.nextSpawnTime = System.currentTimeMillis();
        }

        public Pos getPosition() {
            return position;
        }

        public List<SkyblockMobEntity> getActiveEntities() {
            activeEntities.removeIf(mob -> mob.isRemoved() || mob.getInstance() == null);
            return activeEntities;
        }

        public long getNextSpawnTime() {
            return nextSpawnTime;
        }

        public void setNextSpawnTime(long nextSpawnTime) {
            this.nextSpawnTime = nextSpawnTime;
        }
    }
}
