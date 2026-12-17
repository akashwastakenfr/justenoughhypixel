package fun.ascent.skyblock.dungeon;

import net.kyori.adventure.key.Key;
import net.minestom.server.MinecraftServer;
import net.minestom.server.instance.Chunk;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.LightingChunk;
import net.minestom.server.instance.Section;
import net.minestom.server.instance.block.Block;
import net.minestom.server.registry.DynamicRegistry;
import net.minestom.server.registry.RegistryKey;
import net.minestom.server.world.DimensionType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Lighting helpers for dungeon instances: custom dark dimension type,
 * chunk-scoped relighting, pooled-instance chunk reset and sparse ceiling lights.
 *
 * <p>Intended DungeonInstance flow after pasting rooms/doors/arena:
 * <pre>
 *   DungeonLighting.resetChunks(instance);          // when acquiring from pool (or on return)
 *   ... preload/paste rooms, doors, arena ...
 *   DungeonLighting.placeRoomLights(instance, roomCells);
 *   DungeonLighting.relight(instance, instance.getChunks()); // single call
 * </pre>
 */
public final class DungeonLighting {

    /** Catacombs-like ambient light: dark, but visible without torches. */
    public static final float DUNGEON_AMBIENT_LIGHT = 0.12f;

    /** Block-light level used for room ceiling lights (within 10-13). */
    public static final int ROOM_LIGHT_LEVEL = 12;

    /** Default ceiling search height above the walkable floor. */
    public static final int DEFAULT_CEILING_SEARCH = 32;

    private static final int MIN_LIGHT_Y_ABOVE_FLOOR = 5; // above 2-block player head space
    private static final int LIGHT_EDGE_INSET = 5;        // keeps lights away from edge doorways
    private static final int EXISTING_LIGHT_CHECK_RADIUS = 4;

    private static final double[][] LIGHT_SLOTS = {
            {0.50, 0.50}, {0.50, 0.25}, {0.25, 0.50}, {0.75, 0.50}, {0.50, 0.75},
            {0.25, 0.25}, {0.75, 0.75}, {0.75, 0.25}, {0.25, 0.75}
    };

    private static volatile RegistryKey<DimensionType> dungeonDimensionKey;
    private static volatile Block roomLightBlock;

    private DungeonLighting() {}

    /**
     * Dimension type for dungeons: no skylight, ceiling enabled, fixed time,
     * ambient light 0.12 (within the 0.08-0.15 range).
     */
    public static DimensionType createDimensionType() {
        return DimensionType.builder()
                .fixedTime(true)
                .skylight(false)
                .ceiling(true)
                .ambientLight(DUNGEON_AMBIENT_LIGHT)
                .build();
    }

    /**
     * Registers (once) and returns the dungeon DimensionType registry key.
     * Call after {@code MinecraftServer.init()}. Use with
     * {@code InstanceManager.createInstanceContainer(DungeonLighting.registerDimensionType(), LightingChunk::new)}.
     */
    public static synchronized RegistryKey<DimensionType> registerDimensionType() {
        RegistryKey<DimensionType> key = dungeonDimensionKey;
        if (key != null) return key;

        DynamicRegistry<DimensionType> registry = MinecraftServer.getDimensionTypeRegistry();
        Key id = Key.key("ascent", "dungeon");
        RegistryKey<DimensionType> existing = null;
        try {
            existing = registry.getKey(id);
        } catch (RuntimeException ignored) {}
        dungeonDimensionKey = existing != null ? existing : registry.register(id, createDimensionType());
        return dungeonDimensionKey;
    }

    /**
     * Relights only the supplied chunks with one LightingChunk.relight call.
     * Null/foreign/duplicate chunks are filtered out. Each LightingChunk is
     * invalidated by relight itself (heightmaps + block/sky light).
     */
    public static void relight(Instance instance, Collection<? extends Chunk> chunks) {
        if (instance == null || chunks == null || chunks.isEmpty()) return;
        Set<Chunk> relevant = new LinkedHashSet<>();
        for (Chunk chunk : chunks) {
            if (chunk != null && chunk.getInstance() == instance) relevant.add(chunk);
        }
        if (relevant.isEmpty()) return;
        LightingChunk.relight(instance, relevant);
    }

    /**
     * Convenience: collects loaded chunks intersecting the block-coordinate box
     * (inclusive) and relights them in one call.
     */
    public static void relightRegion(Instance instance, int minX, int minZ, int maxX, int maxZ) {
        if (instance == null) return;
        int minCX = minX >> 4, maxCX = maxX >> 4;
        int minCZ = minZ >> 4, maxCZ = maxZ >> 4;
        List<Chunk> chunks = new ArrayList<>();
        for (int cx = minCX; cx <= maxCX; cx++) {
            for (int cz = minCZ; cz <= maxCZ; cz++) {
                Chunk chunk = instance.getChunk(cx, cz);
                if (chunk != null) chunks.add(chunk);
            }
        }
        relight(instance, chunks);
    }

    /**
     * Clears all block data in loaded chunks (palette fill(0) per section) and
     * invalidates them. Call when returning a pooled instance or before pasting
     * a fresh dungeon into a reused container. This is what makes per-paste
     * air-cell clearing unnecessary in steady state.
     */
    public static void resetChunks(Instance instance) {
        if (instance == null) return;
        for (Chunk chunk : instance.getChunks()) {
            if (chunk == null) continue;
            for (int sectionIndex = chunk.getMinSection(); sectionIndex < chunk.getMaxSection(); sectionIndex++) {
                Section section = chunk.getSection(sectionIndex);
                if (section != null) section.blockPalette().fill(0);
            }
            chunk.invalidate();
        }
    }

    /** Alias for {@link #resetChunks(Instance)} used on pooled InstanceContainers. */
    public static void cleanup(InstanceContainer instance) {
        resetChunks(instance);
    }

    /**
     * A rectangular room cell in world coordinates.
     *
     * @param minX         minimum world X (inclusive)
     * @param minZ         minimum world Z (inclusive)
     * @param sizeX        X extent in blocks (e.g. 31)
     * @param sizeZ        Z extent in blocks (e.g. 31)
     * @param floorY       walkable floor Y (e.g. 66); lights are kept above floorY + 5
     * @param ceilingSearchTopY top Y to start scanning downward for a ceiling pocket
     *                          (e.g. floorY + 32)
     */
    public record RoomCell(int minX, int minZ, int sizeX, int sizeZ, int floorY, int ceilingSearchTopY) {
        public RoomCell(int minX, int minZ, int sizeX, int sizeZ, int floorY) {
            this(minX, minZ, sizeX, sizeZ, floorY, floorY + DEFAULT_CEILING_SEARCH);
        }

        public RoomCell {
            if (sizeX <= 0 || sizeZ <= 0) throw new IllegalArgumentException("RoomCell size must be positive");
        }
    }

    /**
     * Places a small number of invisible ceiling light blocks (level 12) in each
     * room cell: 2-3 for a 31x31 cell, scaling with area up to 8 for large cells.
     * Lights sit in air near the ceiling, above player head height, inset from
     * edges (doorways are centered on cell edges) and skip columns that already
     * have a light source nearby.
     *
     * @return total number of light blocks placed
     */
    public static int placeRoomLights(Instance instance, Collection<RoomCell> roomCells) {
        if (instance == null || roomCells == null || roomCells.isEmpty()) return 0;
        Block light = roomLightBlock();
        int placedTotal = 0;

        for (RoomCell cell : roomCells) {
            if (cell == null) continue;
            long areaLong = (long) cell.sizeX() * cell.sizeZ();
            int area = (int) Math.min(Integer.MAX_VALUE, areaLong);
            int lightsToPlace = Math.max(2, Math.min(8, 2 + (area + 500) / 1000));
            int minY = cell.floorY() + MIN_LIGHT_Y_ABOVE_FLOOR;
            int searchTopY = Math.max(cell.ceilingSearchTopY(), minY + 8);

            int insetX = Math.min(LIGHT_EDGE_INSET, Math.max(1, cell.sizeX() / 4));
            int insetZ = Math.min(LIGHT_EDGE_INSET, Math.max(1, cell.sizeZ() / 4));
            int usableX = Math.max(0, cell.sizeX() - 1 - 2 * insetX);
            int usableZ = Math.max(0, cell.sizeZ() - 1 - 2 * insetZ);

            int placed = 0;
            for (double[] slot : LIGHT_SLOTS) {
                if (placed >= lightsToPlace) break;
                int x = cell.minX() + insetX + (int) Math.round(slot[0] * usableX);
                int z = cell.minZ() + insetZ + (int) Math.round(slot[1] * usableZ);
                if (!instance.isChunkLoaded(x >> 4, z >> 4)) continue;

                int y = findCeilingPocketY(instance, x, z, minY, cell.floorY(), searchTopY);
                if (y < minY) continue;
                if (hasNearbyLightSource(instance, x, y, z)) continue;

                instance.setBlock(x, y, z, light);
                placed++;
                placedTotal++;
            }
        }
        return placedTotal;
    }

    private static Block roomLightBlock() {
        Block cached = roomLightBlock;
        if (cached != null) return cached;
        Block light = Block.LIGHT;
        try {
            light = light.withProperty("level", String.valueOf(ROOM_LIGHT_LEVEL));
        } catch (RuntimeException ignored) {}
        roomLightBlock = light;
        return light;
    }

    /**
     * Finds the highest air block directly under a ceiling-like non-air block,
     * scanning down from searchTopY to the floor. A ceiling pocket below minY
     * (floorY + 5) means the room is too low for ceiling lights -> no placement.
     * If the column has no ceiling at all within the scan range (e.g. search top
     * is below a very high roof), falls back to the highest air pocket at/above
     * minY. Returns Integer.MIN_VALUE if no safe spot exists.
     */
    private static int findCeilingPocketY(Instance instance, int x, int z, int minY, int floorY, int searchTopY) {
        int highestAir = Integer.MIN_VALUE;
        int bottom = floorY + 1;
        for (int y = searchTopY; y >= bottom; y--) {
            Block block = instance.getBlock(x, y, z);
            if (!block.isAir()) continue;
            if (y >= minY && highestAir == Integer.MIN_VALUE) highestAir = y;
            Block above = instance.getBlock(x, y + 1, z);
            if (above.isAir() || above.isLiquid()) continue;
            if (isLightSource(above)) return Integer.MIN_VALUE;
            return y >= minY ? y : Integer.MIN_VALUE;
        }
        return highestAir;
    }

    private static boolean hasNearbyLightSource(Instance instance, int x, int y, int z) {
        int r = EXISTING_LIGHT_CHECK_RADIUS;
        int y0 = Math.max(instance.getCachedDimensionType().minY(), y - 2);
        int y1 = y + 2;
        for (int dx = -r; dx <= r; dx++) {
            int px = x + dx;
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r) continue;
                int pz = z + dz;
                if (!instance.isChunkLoaded(px >> 4, pz >> 4)) continue;
                for (int py = y0; py <= y1; py++) {
                    if (isLightSource(instance.getBlock(px, py, pz))) return true;
                }
            }
        }
        return false;
    }

    private static boolean isLightSource(Block block) {
        if (block == null || block.isAir()) return false;
        String key = block.key().value();
        if (key.equals("light") || key.contains("torch") || key.contains("lantern")
                || key.contains("glowstone") || key.contains("sea_lantern")
                || key.contains("shroomlight") || key.contains("froglight")
                || key.contains("candle") || key.equals("lava") || key.equals("fire")
                || key.contains("campfire") || key.contains("jack_o_lantern")
                || key.contains("redstone_lamp") || key.contains("beacon")
                || key.contains("glow_lichen")) {
            return true;
        }
        try {
            return block.registry().lightEmission() > 0;
        } catch (RuntimeException ignored) {
            return false;
        }
    }
}
