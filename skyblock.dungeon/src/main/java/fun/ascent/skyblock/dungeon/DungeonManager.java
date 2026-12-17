package fun.ascent.skyblock.dungeon;

import fun.ascent.skyblock.dungeon.generation.DungeonConfig;
import fun.ascent.skyblock.dungeon.generation.DungeonGenerator;
import fun.ascent.skyblock.dungeon.template.RoomTemplateLoader;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.world.WorldHandler;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.InstanceManager;
import net.minestom.server.instance.LightingChunk;
import net.minestom.server.timer.TaskSchedule;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

public class DungeonManager {

    private static final Path ROOMS_DIR = Path.of("skyblock.dungeon", "akyblockResources", "dungeonRooms");

    private static DungeonManager instance;

    private final RoomTemplateLoader templates = new RoomTemplateLoader();
    private final Map<UUID, DungeonInstance> activeDungeons = new ConcurrentHashMap<>();
    private final Map<UUID, DungeonInstance> playerDungeonMap = new ConcurrentHashMap<>();
    private final Queue<InstanceContainer> instancePool = new ConcurrentLinkedQueue<>();

    private DungeonManager() {}

    public static DungeonManager get() {
        if (instance == null) instance = new DungeonManager();
        return instance;
    }

    public void initialize() {
        try {
            templates.loadAll(ROOMS_DIR);
        } catch (IOException e) {
            System.err.println("[Dungeon] Failed to load room templates: " + e.getMessage());
        }
    }

    /**
     * Finds a run for this player or creates a new one. Only the player's own
     * current session/party instance is reused; unrelated players are never
     * merged into someone else's joinable dungeon.
     */
    public DungeonInstance findOrCreateDungeon(DungeonFloor floor, UUID playerUuid) {
        DungeonInstance existing = playerDungeonMap.get(playerUuid);
        if (existing != null && existing.floor() == floor && existing.isJoinable()) {
            return existing;
        }
        return createDungeon(floor);
    }

    /** Explicitly joins a player to an existing party instance (same-party flow). */
    public DungeonInstance joinExisting(DungeonFloor floor, UUID playerUuid, DungeonInstance target) {
        if (target != null && !target.isDestroyed() && !target.isCompleted() && target.floor() == floor) {
            return target;
        }
        return findOrCreateDungeon(floor, playerUuid);
    }

    public DungeonInstance createDungeon(DungeonFloor floor) {
        UUID id = UUID.randomUUID();

        DungeonConfig config = new DungeonConfig(floor);
        DungeonGenerator generator = new DungeonGenerator(config);
        long seed = System.nanoTime();
        generator.generate(seed);
        generator.printGrid(seed);

        InstanceContainer container = acquireInstance();
        container.setTag(WorldHandler.worldID, "dungeon_" + id.toString().substring(0, 8));
        DungeonInstance dungeon = new DungeonInstance(id, floor, generator, container);
        dungeon.buildWorld(templates);

        activeDungeons.put(id, dungeon);
        System.out.printf("[Dungeon] Created %s dungeon: %s%n", floor.shortName(), id);
        return dungeon;
    }

    public void addPlayer(Player player, DungeonInstance dungeon) {
        playerDungeonMap.put(player.getUuid(), dungeon);
        if (player instanceof SkyblockPlayer sp) {
            dungeon.addMember(sp);
            MinecraftServer.getSchedulerManager()
                    .buildTask(() -> {
                        if (sp.isOnline() && sp.getInstance() == dungeon.instance()) {
                            dungeon.sendWelcome(sp);
                        }
                    })
                    .delay(TaskSchedule.tick(5))
                    .schedule();
        }
        player.setInstance(dungeon.instance(), dungeon.spawnPosition());
    }

    /** Tracks a player who is being spawned directly into the dungeon instance. */
    public void prepareJoin(SkyblockPlayer player, DungeonInstance dungeon) {
        playerDungeonMap.put(player.getUuid(), dungeon);
        dungeon.addMember(player);
    }

    public void trackPlayer(UUID playerUuid, DungeonInstance dungeon) {
        playerDungeonMap.put(playerUuid, dungeon);
    }

    public void removePlayer(Player player) {
        DungeonInstance dungeon = playerDungeonMap.remove(player.getUuid());
        if (dungeon == null) return;
        if (player instanceof SkyblockPlayer sp) {
            dungeon.removeMember(sp);
        }
        scheduleDestroyIfEmpty(dungeon);
    }

    private void scheduleDestroyIfEmpty(DungeonInstance dungeon) {
        if (dungeon.isDestroyed()) return;
        MinecraftServer.getSchedulerManager().buildTask(() -> {
            if (dungeon.isDestroyed()) return;
            boolean anyOnline = dungeon.members().values().stream().anyMatch(Player::isOnline);
            if (!anyOnline) {
                destroyDungeon(dungeon.id());
            }
        }).delay(TaskSchedule.seconds(15)).schedule();
    }

    public DungeonInstance getDungeon(UUID playerUUID) {
        return playerDungeonMap.get(playerUUID);
    }

    public void destroyDungeon(UUID dungeonId) {
        DungeonInstance dungeon = activeDungeons.remove(dungeonId);
        if (dungeon == null) return;

        dungeon.onDestroy();
        playerDungeonMap.values().removeIf(d -> d.id().equals(dungeonId));

        InstanceContainer container = dungeon.instance();
        InstanceManager manager = MinecraftServer.getInstanceManager();
        manager.unregisterInstance(container);
        returnInstance(container);

        System.out.printf("[Dungeon] Destroyed dungeon: %s%n", dungeonId);
    }

    private InstanceContainer acquireInstance() {
        InstanceContainer pooled = instancePool.poll();
        if (pooled != null) {
            try {
                MinecraftServer.getInstanceManager().registerInstance(pooled);
                return pooled;
            } catch (Exception e) {
                System.err.println("[Dungeon] Failed to reuse pooled instance: " + e.getMessage());
            }
        }

        InstanceManager manager = MinecraftServer.getInstanceManager();
        InstanceContainer container;
        try {
            // Caves dimension has no skylight/ceiling, matching the Catacombs.
            container = manager.createInstanceContainer(net.minestom.server.world.DimensionType.OVERWORLD_CAVES);
            container.setChunkSupplier(LightingChunk::new);
        } catch (Throwable t) {
            container = manager.createInstanceContainer();
            container.setChunkSupplier(LightingChunk::new);
        }
        return container;
    }

    public void returnInstance(InstanceContainer container) {
        if (container == null) return;
        if (instancePool.size() < 4) {
            instancePool.offer(container);
        }
    }

    public RoomTemplateLoader templates() {
        return templates;
    }

    public Map<UUID, DungeonInstance> activeDungeons() {
        return activeDungeons;
    }
}
