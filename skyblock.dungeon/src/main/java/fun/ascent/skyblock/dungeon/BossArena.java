package fun.ascent.skyblock.dungeon;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.instance.Chunk;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Dedicated boss arena built far away from the Catacombs room grid.
 *
 * <p>The arena is a 45x45 enclosed stone-brick hall (per-floor colour theme,
 * lit with sea lanterns and torches) located around X/Z = 4096. The party is
 * teleported here after clearing the Blood Room's Watcher waves and stepping
 * through the portal.</p>
 */
final class BossArena {

    static final int CENTER_X = 4096;
    static final int CENTER_Z = 4096;
    static final int FLOOR_Y = 66;      // solid floor block Y; entities stand on FLOOR_Y + 1
    static final int INTERIOR = 22;     // interior half-width (45x45 playable area)
    static final int WALL_Y0 = FLOOR_Y + 1;
    static final int WALL_HEIGHT = 11;  // walls from y=67..77
    static final int ROOF_Y = WALL_Y0 + WALL_HEIGHT; // y=78

    private final DungeonFloor floor;
    private final Block floorBlock;
    private final Block floorAccent;
    private final Block wallBlock;
    private final Block wallAccent;
    private final Block pillarBlock;
    private final Block lightBlock;
    private final List<int[]> pillars = new ArrayList<>();

    BossArena(DungeonFloor floor) {
        this.floor = floor;
        Theme theme = themeFor(floor);
        this.floorBlock = theme.floor();
        this.floorAccent = theme.accent();
        this.wallBlock = theme.wall();
        this.wallAccent = theme.accent();
        this.pillarBlock = theme.pillar();
        this.lightBlock = Block.SEA_LANTERN;
    }

    private record Theme(Block floor, Block accent, Block wall, Block pillar) {}

    private static Theme themeFor(DungeonFloor floor) {
        return switch (floor) {
            case ENTRANCE -> new Theme(Block.STONE_BRICKS, Block.COBBLESTONE, Block.STONE_BRICKS, Block.CHISELED_STONE_BRICKS);
            case FLOOR_1, MASTER_1 -> new Theme(Block.STONE_BRICKS, Block.RED_TERRACOTTA, Block.STONE_BRICKS, Block.CHISELED_STONE_BRICKS);
            case FLOOR_2, MASTER_2 -> new Theme(Block.STONE_BRICKS, Block.LIGHT_BLUE_TERRACOTTA, Block.STONE_BRICKS, Block.QUARTZ_BLOCK);
            case FLOOR_3, MASTER_3 -> new Theme(Block.STONE_BRICKS, Block.QUARTZ_BLOCK, Block.STONE_BRICKS, Block.CHISELED_STONE_BRICKS);
            case FLOOR_4, MASTER_4 -> new Theme(Block.MOSSY_STONE_BRICKS, Block.LIME_TERRACOTTA, Block.STONE_BRICKS, Block.MOSSY_STONE_BRICKS);
            case FLOOR_5, MASTER_5 -> new Theme(Block.DEEPSLATE_TILES, Block.GRAY_CONCRETE, Block.DEEPSLATE_BRICKS, Block.POLISHED_BLACKSTONE);
            case FLOOR_6, MASTER_6 -> new Theme(Block.STONE_BRICKS, Block.ORANGE_TERRACOTTA, Block.STONE_BRICKS, Block.CHISELED_STONE_BRICKS);
            case FLOOR_7, MASTER_7 -> new Theme(Block.POLISHED_BLACKSTONE, Block.PURPLE_CONCRETE, Block.DEEPSLATE_BRICKS, Block.POLISHED_BLACKSTONE);
        };
    }

    int minChunkX() { return (CENTER_X - INTERIOR - 2) >> 4; }
    int maxChunkX() { return (CENTER_X + INTERIOR + 2) >> 4; }
    int minChunkZ() { return (CENTER_Z - INTERIOR - 2) >> 4; }
    int maxChunkZ() { return (CENTER_Z + INTERIOR + 2) >> 4; }

    Pos playerSpawn() {
        return new Pos(CENTER_X + 0.5, FLOOR_Y + 1, CENTER_Z + 18.5, 180f, 0f);
    }

    Pos bossSpawn() {
        return new Pos(CENTER_X + 0.5, FLOOR_Y + 1, CENTER_Z + 0.5, 0f, 0f);
    }

    Pos center() {
        return new Pos(CENTER_X + 0.5, FLOOR_Y + 1, CENTER_Z + 0.5);
    }

    /** Point on a ring around the arena centre, valid as a standing position. */
    Pos ringSpot(int index, int count, double radius) {
        double angle = (Math.PI * 2.0 * index) / Math.max(1, count);
        double x = CENTER_X + 0.5 + Math.cos(angle) * radius;
        double z = CENTER_Z + 0.5 + Math.sin(angle) * radius;
        return new Pos(x, FLOOR_Y + 1, z);
    }

    boolean isInside(Pos pos) {
        return Math.abs(pos.x() - (CENTER_X + 0.5)) <= INTERIOR + 1
                && Math.abs(pos.z() - (CENTER_Z + 0.5)) <= INTERIOR + 1;
    }

    void build(InstanceContainer instance) {
        // Preload all arena chunks and wait for them before writing blocks.
        List<CompletableFuture<Chunk>> futures = new ArrayList<>();
        for (int cx = minChunkX(); cx <= maxChunkX(); cx++) {
            for (int cz = minChunkZ(); cz <= maxChunkZ(); cz++) {
                futures.add(instance.loadChunk(cx, cz));
            }
        }
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();

        int min = -INTERIOR - 1; // wall inner edge
        int max = INTERIOR + 1;  // wall outer edge

        // Foundation + floor (y=65 and y=66) and outer wall footprint.
        for (int x = min - 1; x <= max + 1; x++) {
            for (int z = min - 1; z <= max + 1; z++) {
                int wx = CENTER_X + x;
                int wz = CENTER_Z + z;
                instance.setBlock(wx, FLOOR_Y - 1, wz, Block.STONE_BRICKS);
                boolean inner = Math.abs(x) <= INTERIOR && Math.abs(z) <= INTERIOR;
                boolean boundary = !inner && Math.abs(x) <= INTERIOR + 1 && Math.abs(z) <= INTERIOR + 1;
                instance.setBlock(wx, FLOOR_Y, wz, floorPattern(x, z, inner, boundary));
            }
        }

        // Clear playable volume up to the roof so no terrain/air pockets remain.
        for (int y = WALL_Y0; y <= ROOF_Y; y++) {
            for (int x = -INTERIOR; x <= INTERIOR; x++) {
                for (int z = -INTERIOR; z <= INTERIOR; z++) {
                    instance.setBlock(CENTER_X + x, y, CENTER_Z + z, Block.AIR);
                }
            }
        }

        // Walls: 2 blocks thick, y=67..77.
        for (int y = WALL_Y0; y < ROOF_Y; y++) {
            for (int i = min; i <= max; i++) {
                for (int thickness = 0; thickness <= 1; thickness++) {
                    Block b = (y == WALL_Y0 || y == ROOF_Y - 1 || i == min) ? wallBlock : wallBlock;
                    boolean band = (y == WALL_Y0 + 3 || y == WALL_Y0 + 4);
                    Block block = band ? wallAccent : b;
                    // North / south walls
                    placeWall(instance, CENTER_X + i, y, CENTER_Z + min - thickness, block);
                    placeWall(instance, CENTER_X + i, y, CENTER_Z + max + thickness, block);
                    // West / east walls
                    placeWall(instance, CENTER_X + min - thickness, y, CENTER_Z + i, block);
                    placeWall(instance, CENTER_X + max + thickness, y, CENTER_Z + i, block);
                }
            }
        }

        // Corner accent columns.
        int corner = INTERIOR + 1;
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                for (int y = WALL_Y0; y < ROOF_Y; y++) {
                    instance.setBlock(CENTER_X + sx * corner, y, CENTER_Z + sz * corner, pillarBlock);
                }
            }
        }

        // Roof with embedded light blocks.
        for (int x = min - 1; x <= max + 1; x++) {
            for (int z = min - 1; z <= max + 1; z++) {
                boolean light = (x % 7 == 0 && z % 7 == 0);
                Block b = light ? lightBlock : (Math.abs(x) == corner || Math.abs(z) == corner ? pillarBlock : wallBlock);
                instance.setBlock(CENTER_X + x, ROOF_Y, CENTER_Z + z, b);
            }
        }

        // Four interior pillars with lantern caps and torches.
        pillars.clear();
        int p = 15;
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                int px = CENTER_X + sx * p;
                int pz = CENTER_Z + sz * p;
                for (int y = WALL_Y0; y < ROOF_Y - 1; y++) {
                    instance.setBlock(px, y, pz, pillarBlock);
                }
                instance.setBlock(px, ROOF_Y - 1, pz, lightBlock);
                instance.setBlock(px, WALL_Y0, pz, Block.CHISELED_STONE_BRICKS);
                pillars.add(new int[]{px, pz});
            }
        }

        // Wall-mounted lighting + torches along the floor edges (safely lit arena).
        for (int d = -18; d <= 18; d += 6) {
            instance.setBlock(CENTER_X + d, WALL_Y0 + 5, CENTER_Z + min, lightBlock);
            instance.setBlock(CENTER_X + d, WALL_Y0 + 5, CENTER_Z + max, lightBlock);
            instance.setBlock(CENTER_X + min, WALL_Y0 + 5, CENTER_Z + d, lightBlock);
            instance.setBlock(CENTER_X + max, WALL_Y0 + 5, CENTER_Z + d, lightBlock);
        }
        for (int d = -18; d <= 18; d += 6) {
            if (d == 0) continue;
            instance.setBlock(CENTER_X + d, WALL_Y0, CENTER_Z + min + 1, Block.TORCH);
            instance.setBlock(CENTER_X + d, WALL_Y0, CENTER_Z + max - 1, Block.TORCH);
            instance.setBlock(CENTER_X + min + 1, WALL_Y0, CENTER_Z + d, Block.TORCH);
            instance.setBlock(CENTER_X + max - 1, WALL_Y0, CENTER_Z + d, Block.TORCH);
        }

        // Central boss dais pattern + four floor light strips.
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                int dist = Math.abs(dx) + Math.abs(dz);
                if (dist == 4) {
                    instance.setBlock(CENTER_X + dx, FLOOR_Y, CENTER_Z + dz, floorAccent);
                } else if (dist == 0) {
                    instance.setBlock(CENTER_X + dx, FLOOR_Y, CENTER_Z + dz, lightBlock);
                }
            }
        }
        for (int i = 8; i <= 18; i += 5) {
            instance.setBlock(CENTER_X, FLOOR_Y, CENTER_Z + i, floorAccent);
            instance.setBlock(CENTER_X, FLOOR_Y, CENTER_Z - i, floorAccent);
            instance.setBlock(CENTER_X + i, FLOOR_Y, CENTER_Z, floorAccent);
            instance.setBlock(CENTER_X - i, FLOOR_Y, CENTER_Z, floorAccent);
        }

        System.out.printf("[Dungeon] Built boss arena for %s at %d,%d (%s/%s theme)%n",
                floor.shortName(), CENTER_X, CENTER_Z, floorBlock.key().value(), wallAccent.key().value());
    }

    private void placeWall(InstanceContainer instance, int x, int y, int z, Block block) {
        instance.setBlock(x, y, z, block);
    }

    private Block floorPattern(int x, int z, boolean inner, boolean boundary) {
        if (!inner) {
            return boundary ? wallBlock : floorBlock;
        }
        int ax = Math.abs(x), az = Math.abs(z);
        // Decorative cross + corner inlays.
        if (ax == 0 || az == 0) {
            return (Math.floorMod(ax + az, 5) == 0) ? floorAccent : floorBlock;
        }
        if (ax == az && ax >= 6 && ax <= INTERIOR - 2) {
            return floorAccent;
        }
        if ((ax == INTERIOR || az == INTERIOR)) {
            return floorAccent;
        }
        return floorBlock;
    }
}
