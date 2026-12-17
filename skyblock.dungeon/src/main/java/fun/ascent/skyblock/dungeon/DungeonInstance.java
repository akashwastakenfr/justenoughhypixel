package fun.ascent.skyblock.dungeon;

import fun.ascent.common.npc.AscentNpc;
import fun.ascent.skyblock.dungeon.generation.*;
import fun.ascent.common.StringUtility;
import fun.ascent.skyblock.dungeon.npc.DungeonMortStartNPC;
import fun.ascent.skyblock.npc.SkyblockNPCManager;
import fun.ascent.skyblock.dungeon.template.RoomTemplate;
import fun.ascent.skyblock.dungeon.template.RoomTemplateLoader;
import fun.ascent.skyblock.entity.mob.MobCategory;
import fun.ascent.skyblock.entity.mob.dungeon.DungeonMob;
import fun.ascent.common.util.ProxyTransfer;
import fun.ascent.skyblock.player.profiles.ProfileManager;
import fun.ascent.skyblock.player.stats.Stats;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.skill.SkillRegistry;
import fun.ascent.skyblock.player.skill.SkillType;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.EntityType;
import net.minestom.server.instance.Chunk;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.LightingChunk;
import net.minestom.server.instance.block.Block;
import net.minestom.server.timer.Task;
import net.minestom.server.timer.TaskSchedule;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static fun.ascent.common.StringUtility.text;

public class DungeonInstance {

    public static final int ROOM_SIZE = 31;
    public static final int GAP = 1;
    public static final int CELL_STRIDE = ROOM_SIZE + GAP;
    public static final int GRID_ORIGIN_X = -200;
    public static final int GRID_ORIGIN_Z = -200;

    private static final int PASTE_Y = -64;
    private static final int FLOOR_Y = 66;
    private static final int MARKER_DETECT_Y = PASTE_Y + 131;
    private static final int DOOR_CARVE_Y = FLOOR_Y + 3;
    private static final int DOOR_HEIGHT = 4;
    private static final int WALL_CENTER = ROOM_SIZE / 2;
    private static final int L_ROT_OFFSET = 1;

    private final UUID id;
    private final DungeonFloor floor;
    private final DungeonGenerator generator;
    private final InstanceContainer instance;
    private final Map<Room, String> roomNameMap = new HashMap<>();

    private final long createdAt = System.currentTimeMillis();
    private final Map<UUID, SkyblockPlayer> members = new ConcurrentHashMap<>();
    private final List<PendingSpawn> pendingSpawns = new ArrayList<>();
    private final List<DungeonMob> spawnedMobs = new CopyOnWriteArrayList<>();

    private long startedAt = 0;
    private boolean started = false;
    private boolean runStarted = false;
    private boolean startScheduled = false;
    private boolean completed = false;
    private boolean destroyed = false;
    private final List<int[]> lockedDoorBlocks = new ArrayList<>();
    private final Set<UUID> readyPlayers = ConcurrentHashMap.newKeySet();
    private Task startTask;
    private String mortNpcId;
    private int totalNormals = 0;
    private int killedNormals = 0;
    private int spawnedBosses = 0;
    private int entranceWave = 0;
    private int entranceWaveAlive = 0;
    private boolean bonzoRevived = false;
    private int bossAbilityTimer = 0;

    private PendingSpawn bossSpawn;
    private DungeonMob bossMob;
    private BossBar bossBar;
    private Task runTask;

    public DungeonInstance(UUID id, DungeonFloor floor, DungeonGenerator generator, InstanceContainer instance) {
        this.id = id;
        this.floor = floor;
        this.generator = generator;
        this.instance = instance;
    }

    public void buildWorld(RoomTemplateLoader templates) {
        long start = System.nanoTime();
        Random random = new Random();
        Room[][] grid = generator.grid();
        int gridSize = generator.gridSize();

        // Batch preload ALL chunks needed for the entire dungeon grid
        preloadAllChunks(gridSize);

        pasteRooms(random, grid, gridSize, templates);
        processDoors(grid, gridSize, templates, random);

        // Invalidate all chunks and recalculate lighting
        invalidateAllChunks(gridSize);
        LightingChunk.relight(instance, instance.getChunks());

        collectSpawnPoints(grid, gridSize);
        placeStartMort();

        long elapsed = System.nanoTime() - start;
        System.out.printf("[Dungeon] Built world for %s in %.2fms%n", floor.shortName(), elapsed / 1_000_000.0);
    }

    private void preloadAllChunks(int gridSize) {
        int minX = GRID_ORIGIN_X - GAP;
        int maxX = GRID_ORIGIN_X + gridSize * CELL_STRIDE + GAP;
        int minZ = GRID_ORIGIN_Z - GAP;
        int maxZ = GRID_ORIGIN_Z + gridSize * CELL_STRIDE + GAP;

        int minCX = minX >> 4;
        int maxCX = maxX >> 4;
        int minCZ = minZ >> 4;
        int maxCZ = maxZ >> 4;

        List<CompletableFuture<Chunk>> futures = new ArrayList<>();
        for (int cx = minCX; cx <= maxCX; cx++) {
            for (int cz = minCZ; cz <= maxCZ; cz++) {
                futures.add(instance.loadChunk(cx, cz));
            }
        }
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
    }

    private void invalidateAllChunks(int gridSize) {
        int minX = GRID_ORIGIN_X - GAP;
        int maxX = GRID_ORIGIN_X + gridSize * CELL_STRIDE + GAP;
        int minZ = GRID_ORIGIN_Z - GAP;
        int maxZ = GRID_ORIGIN_Z + gridSize * CELL_STRIDE + GAP;

        int minCX = minX >> 4;
        int maxCX = maxX >> 4;
        int minCZ = minZ >> 4;
        int maxCZ = maxZ >> 4;

        for (int cx = minCX; cx <= maxCX; cx++) {
            for (int cz = minCZ; cz <= maxCZ; cz++) {
                Chunk chunk = instance.getChunk(cx, cz);
                if (chunk != null) chunk.invalidate();
            }
        }
    }

    private void pasteRooms(Random random, Room[][] grid, int gridSize, RoomTemplateLoader templates) {
        Set<Room> pasted = new HashSet<>();
        Set<String> usedSchems = new HashSet<>();
        LinkedHashMap<Room, RoomShapeHandler> handlers = generator.shapeHandlers();

        for (int gx = 0; gx < gridSize; gx++) {
            for (int gy = 0; gy < gridSize; gy++) {
                Room room = grid[gx][gy];
                if (pasted.contains(room)) continue;

                RoomShapeHandler handler = handlers.get(room);
                RoomTemplate template = null;
                int pasteRotation = 0;

                boolean isSingle = handler == null || handler.shape() == RoomShape.SINGLE;
                int connectionCount = isSingle ? countConnections(room) : 0;

                Set<String> triedNames = new HashSet<>();
                for (int attempt = 0; attempt < 30; attempt++) {
                    RoomTemplate candidate = pickTemplate(random, room, handler, templates, usedSchems);
                    if (candidate == null) break;
                    if (!triedNames.add(candidate.name())) continue;

                    if (isSingle && countTemplateMarkers(candidate) < connectionCount) continue;

                    int rot = computePasteRotation(handler, room, candidate);
                    if (validateRotation(room, candidate, rot)) {
                        template = candidate;
                        pasteRotation = rot;
                        break;
                    }
                }

                if (template == null) {
                    List<RoomTemplate> allCandidates = getAllTemplates(room, handler, templates);
                    if (allCandidates.isEmpty()) {
                        allCandidates = templates.getByShape(RoomShape.SINGLE);
                    }
                    int bestScore = Integer.MIN_VALUE;
                    for (RoomTemplate candidate : allCandidates) {
                        for (int rot = 0; rot < (isSingle ? 4 : 1); rot++) {
                            int effectiveRot = isSingle ? rot : computePasteRotation(handler, room, candidate);
                            if (!validateRotation(room, candidate, effectiveRot)) continue;
                            int coverage = countMarkerCoverage(room, candidate, effectiveRot);
                            int markerCount = countTemplateMarkers(candidate);
                            int score = coverage * 100 + markerCount;
                            if (score > bestScore) {
                                bestScore = score;
                                template = candidate;
                                pasteRotation = effectiveRot;
                            }
                        }
                    }
                }

                if (template == null) {
                    List<RoomTemplate> allCandidates = getAllTemplates(room, handler, templates);
                    if (allCandidates.isEmpty()) {
                        allCandidates = templates.getByShape(RoomShape.SINGLE);
                    }
                    int bestCoverage = -1;
                    for (RoomTemplate candidate : allCandidates) {
                        for (int rot = 0; rot < (isSingle ? 4 : 1); rot++) {
                            int effectiveRot = isSingle ? rot : computePasteRotation(handler, room, candidate);
                            int coverage = countMarkerCoverage(room, candidate, effectiveRot);
                            if (coverage > bestCoverage) {
                                bestCoverage = coverage;
                                template = candidate;
                                pasteRotation = effectiveRot;
                            }
                        }
                    }
                }

                if (template == null) {
                    if (handler != null) pasted.addAll(handler.rooms());
                    else pasted.add(room);
                    continue;
                }

                int minGx = gx, minGy = gy;
                if (handler != null) {
                    for (Room r : handler.rooms()) {
                        minGx = Math.min(minGx, r.position().x());
                        minGy = Math.min(minGy, r.position().y());
                    }
                }

                int worldX = GRID_ORIGIN_X + minGx * CELL_STRIDE;
                int worldZ = GRID_ORIGIN_Z + minGy * CELL_STRIDE;
                template.paste(instance, worldX, PASTE_Y, worldZ, pasteRotation);

                if (handler != null) {
                    for (Room r : handler.rooms()) roomNameMap.put(r, template.name());
                    pasted.addAll(handler.rooms());
                } else {
                    roomNameMap.put(room, template.name());
                    pasted.add(room);
                }
            }
        }
    }

    private boolean validateRotation(Room room, RoomTemplate template, int rotation) {
        int[] markers = template.doorMarkers();
        if (markers == null) return true;

        boolean[] connections = getEffectiveConnections(room);

        int[] rotatedMarkers = new int[4];
        for (int dir = 0; dir < 4; dir++) {
            rotatedMarkers[(dir + rotation) % 4] = markers[dir];
        }

        for (int dir = 0; dir < 4; dir++) {
            if (rotatedMarkers[dir] == RoomTemplate.DOOR_REQUIRED && !connections[dir]) return false;
        }
        return true;
    }

    private int countConnections(Room room) {
        int count = 0;
        for (boolean c : getConnectionDirections(room)) {
            if (c) count++;
        }
        return count;
    }

    private int countTemplateMarkers(RoomTemplate template) {
        int[] markers = template.doorMarkers();
        if (markers == null) return 0;
        int count = 0;
        for (int m : markers) {
            if (m != RoomTemplate.DOOR_NONE) count++;
        }
        return count;
    }

    private int countMarkerCoverage(Room room, RoomTemplate template, int rotation) {
        int[] markers = template.doorMarkers();
        if (markers == null) return 0;

        boolean[] connections = getEffectiveConnections(room);
        int covered = 0;
        for (int dir = 0; dir < 4; dir++) {
            int rotatedDir = (dir + rotation) % 4;
            if (connections[rotatedDir] && markers[dir] != RoomTemplate.DOOR_NONE) {
                covered++;
            }
        }
        return covered;
    }

    private boolean[] getEffectiveConnections(Room room) {
        LinkedHashMap<Room, RoomShapeHandler> handlers = generator.shapeHandlers();
        RoomShapeHandler handler = handlers.get(room);
        if (handler != null && handler.rooms().size() > 1) {
            boolean[] connections = new boolean[4];
            for (Room cell : handler.rooms()) {
                boolean[] cellDirs = getConnectionDirections(cell);
                for (int i = 0; i < 4; i++) connections[i] |= cellDirs[i];
            }
            return connections;
        }
        return getConnectionDirections(room);
    }

    private int computePasteRotation(RoomShapeHandler handler, Room room, RoomTemplate template) {
        if (handler == null || handler.shape() == RoomShape.SINGLE) {
            return computeSingleRotation(room, template);
        }
        if (handler.shape() == RoomShape.SQUARE) return 0;

        GridPoint[] points = handler.rooms().stream().map(Room::position).toArray(GridPoint[]::new);
        RoomShape.ShapeIdentification id = RoomShape.identify(points);
        int generatorRot = id.rotation();

        if (handler.shape() == RoomShape.L_SHAPE) {
            return (generatorRot + L_ROT_OFFSET) % 4;
        }
        return generatorRot;
    }

    private int computeSingleRotation(Room room, RoomTemplate template) {
        int[] markers = template.doorMarkers();
        if (markers == null) return 0;

        boolean[] connections = getConnectionDirections(room);
        int gridSize = generator.gridSize();
        boolean[] onEdge = {
                room.position().y() == 0,
                room.position().x() == gridSize - 1,
                room.position().y() == gridSize - 1,
                room.position().x() == 0
        };

        int bestRot = 0;
        int bestScore = Integer.MIN_VALUE;

        for (int rot = 0; rot < 4; rot++) {
            int score = 0;
            boolean valid = true;

            int[] rotatedMarkers = new int[4];
            for (int dir = 0; dir < 4; dir++) {
                rotatedMarkers[(dir + rot) % 4] = markers[dir];
            }

            for (int dir = 0; dir < 4; dir++) {
                int marker = rotatedMarkers[dir];

                if (marker == RoomTemplate.DOOR_REQUIRED) {
                    if (connections[dir]) score += 10;
                    else { valid = false; break; }
                } else if (marker == RoomTemplate.DOOR_OPTIONAL) {
                    if (connections[dir]) score += 5;
                    else if (onEdge[dir]) score -= 3;
                } else if (marker == RoomTemplate.DOOR_NONE) {
                    if (connections[dir]) score -= 50;
                }
            }

            if (valid && score > bestScore) {
                bestScore = score;
                bestRot = rot;
            }
        }
        return bestRot;
    }

    private boolean[] getConnectionDirections(Room room) {
        boolean[] dirs = new boolean[4];
        GridPoint pos = room.position();
        for (Room connected : room.connections()) {
            GridPoint cPos = connected.position();
            int dx = cPos.x() - pos.x();
            int dy = cPos.y() - pos.y();
            if (dy == -1) dirs[0] = true;
            else if (dx == 1) dirs[1] = true;
            else if (dy == 1) dirs[2] = true;
            else if (dx == -1) dirs[3] = true;
        }
        return dirs;
    }

    private void processDoors(Room[][] grid, int gridSize, RoomTemplateLoader templates, Random random) {
        Set<Long> processed = new HashSet<>();

        for (int gx = 0; gx < gridSize; gx++) {
            for (int gy = 0; gy < gridSize; gy++) {
                Room room = grid[gx][gy];
                int cellX = GRID_ORIGIN_X + gx * CELL_STRIDE;
                int cellZ = GRID_ORIGIN_Z + gy * CELL_STRIDE;

                int[][] neighbors = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
                int[][] markerPos = {
                        {cellX + WALL_CENTER, cellZ},
                        {cellX + ROOM_SIZE - 1, cellZ + WALL_CENTER},
                        {cellX + WALL_CENTER, cellZ + ROOM_SIZE - 1},
                        {cellX, cellZ + WALL_CENTER}
                };

                for (int dir = 0; dir < 4; dir++) {
                    int ngx = gx + neighbors[dir][0];
                    int ngy = gy + neighbors[dir][1];

                    long key = pairKey(gx, gy, ngx, ngy, gridSize);
                    if (!processed.add(key)) continue;

                    boolean hasNeighbor = ngx >= 0 && ngx < gridSize && ngy >= 0 && ngy < gridSize;
                    if (!hasNeighbor || !isConnected(room, grid[ngx][ngy])) {
                        clearMarker(markerPos[dir][0], markerPos[dir][1]);
                        continue;
                    }

                    int nCellX = GRID_ORIGIN_X + ngx * CELL_STRIDE;
                    int nCellZ = GRID_ORIGIN_Z + ngy * CELL_STRIDE;
                    int oppositeDir = (dir + 2) % 4;
                    int[][] nMarkerPos = {
                            {nCellX + WALL_CENTER, nCellZ},
                            {nCellX + ROOM_SIZE - 1, nCellZ + WALL_CENTER},
                            {nCellX + WALL_CENTER, nCellZ + ROOM_SIZE - 1},
                            {nCellX, nCellZ + WALL_CENTER}
                    };

                    boolean thisLoaded = instance.isChunkLoaded(markerPos[dir][0] >> 4, markerPos[dir][1] >> 4);
                    boolean otherLoaded = instance.isChunkLoaded(nMarkerPos[oppositeDir][0] >> 4, nMarkerPos[oppositeDir][1] >> 4);

                    Block thisMarker = thisLoaded ? instance.getBlock(markerPos[dir][0], MARKER_DETECT_Y, markerPos[dir][1]) : Block.AIR;
                    Block otherMarker = otherLoaded ? instance.getBlock(nMarkerPos[oppositeDir][0], MARKER_DETECT_Y, nMarkerPos[oppositeDir][1]) : Block.AIR;
                    boolean thisHasMarker = isMarkerRequired(thisMarker) || isMarkerOptional(thisMarker);
                    boolean otherHasMarker = isMarkerRequired(otherMarker) || isMarkerOptional(otherMarker);

                    // Always carve a doorway for every connected pair; some custom room
                    // templates don't carry door markers, which previously left solid walls.
                    carveDoor(gx, gy, dir);

                    Room neighbor = grid[ngx][ngy];
                    DoorType doorType = classifyDoor(room, neighbor);
                    pasteDoorSchematic(templates, random, gx, gy, dir, doorType);

                    if (doorType == DoorType.WITHER && shouldPlaceWitherBlock(room, neighbor)) {
                        placeDoorBlock(gx, gy, dir, Block.COAL_BLOCK);
                    } else if (doorType == DoorType.BLOOD) {
                        placeDoorBlock(gx, gy, dir, Block.RED_CONCRETE);
                    } else if (doorType == DoorType.STARTER) {
                        placeDoorBlock(gx, gy, dir, Block.CHISELED_STONE_BRICKS);
                    }

                    clearMarker(markerPos[dir][0], markerPos[dir][1]);
                    clearMarker(nMarkerPos[oppositeDir][0], nMarkerPos[oppositeDir][1]);
                }
            }
        }
    }

    private void clearMarker(int mx, int mz) {
        if (!instance.isChunkLoaded(mx >> 4, mz >> 4)) return;
        Block block = instance.getBlock(mx, MARKER_DETECT_Y, mz);
        if (isMarkerRequired(block) || isMarkerOptional(block)) {
            instance.setBlock(mx, MARKER_DETECT_Y, mz, Block.STONE_BRICKS);
        }
    }

    private boolean shouldPlaceWitherBlock(Room roomA, Room roomB) {
        if (roomA.type() == RoomType.FAIRY || roomB.type() == RoomType.FAIRY) {
            Room fairy = roomA.type() == RoomType.FAIRY ? roomA : roomB;
            Room other = roomA.type() == RoomType.FAIRY ? roomB : roomA;
            int fairyIdx = mainPathIndex(fairy);
            int otherIdx = mainPathIndex(other);
            return otherIdx > fairyIdx;
        }
        return true;
    }

    private int mainPathIndex(Room room) {
        List<Room> mainPath = generator.mainPath();
        int idx = mainPath.indexOf(room);
        if (idx >= 0) return idx;

        LinkedHashMap<Room, RoomShapeHandler> handlers = generator.shapeHandlers();
        RoomShapeHandler handler = handlers.get(room);
        if (handler != null) {
            for (Room cell : handler.rooms()) {
                idx = mainPath.indexOf(cell);
                if (idx >= 0) return idx;
            }
        }
        return -1;
    }

    private DoorType classifyDoor(Room roomA, Room roomB) {
        if (roomA == null || roomB == null) return DoorType.NORMAL;

        if (roomA.type() == RoomType.SPAWN || roomB.type() == RoomType.SPAWN) return DoorType.STARTER;
        if (roomA.type() == RoomType.BLOOD || roomB.type() == RoomType.BLOOD) return DoorType.BLOOD;

        if (areConsecutiveOnMainPath(roomA, roomB)
                && isWitherEligible(roomA.type()) && isWitherEligible(roomB.type())) {
            return DoorType.WITHER;
        }

        return DoorType.NORMAL;
    }

    private boolean areConsecutiveOnMainPath(Room roomA, Room roomB) {
        int idxA = mainPathIndex(roomA);
        int idxB = mainPathIndex(roomB);
        if (idxA < 0 || idxB < 0) return false;
        return Math.abs(idxA - idxB) == 1;
    }

    private boolean isWitherEligible(RoomType type) {
        return type == RoomType.NORMAL || type == RoomType.FAIRY;
    }

    private void pasteDoorSchematic(RoomTemplateLoader templates, Random random,
                                    int gx, int gy, int dir, DoorType doorType) {
        RoomTemplate doorTemplate = pickDoorTemplate(templates, random, doorType);
        if (doorTemplate == null) return;

        int cellX = GRID_ORIGIN_X + gx * CELL_STRIDE;
        int cellZ = GRID_ORIGIN_Z + gy * CELL_STRIDE;
        int halfW = doorTemplate.width() / 2;
        int halfL = doorTemplate.length() / 2;

        int doorX, doorZ, rotation;
        switch (dir) {
            case 0 -> { doorX = cellX + WALL_CENTER - halfW; doorZ = cellZ - GAP - halfL; rotation = 3; }
            case 1 -> { doorX = cellX + ROOM_SIZE - halfL; doorZ = cellZ + WALL_CENTER - halfW; rotation = 0; }
            case 2 -> { doorX = cellX + WALL_CENTER - halfW; doorZ = cellZ + ROOM_SIZE - halfL; rotation = 1; }
            default -> { doorX = cellX - GAP - halfL; doorZ = cellZ + WALL_CENTER - halfW; rotation = 2; }
        }

        doorTemplate.paste(instance, doorX, FLOOR_Y + 2, doorZ, rotation);
    }

    private RoomTemplate pickDoorTemplate(RoomTemplateLoader templates, Random random, DoorType doorType) {
        return switch (doorType) {
            case BLOOD -> templates.get("BloodDoor");
            case STARTER -> templates.get("StarterDoor");
            case WITHER -> {
                RoomTemplate t1 = templates.get("WitherDoor-1");
                RoomTemplate t2 = templates.get("WitherDoor-2");
                if (t1 == null) yield t2;
                if (t2 == null) yield t1;
                yield random.nextBoolean() ? t1 : t2;
            }
            case NORMAL -> {
                List<RoomTemplate> options = new ArrayList<>();
                for (int i = 1; i <= 3; i++) {
                    RoomTemplate t = templates.get("NormalDoor-" + i);
                    if (t != null) options.add(t);
                }
                yield options.isEmpty() ? null : options.get(random.nextInt(options.size()));
            }
        };
    }

    private boolean isMarkerRequired(Block block) {
        return block.compare(Block.CARVED_PUMPKIN) || block.compare(Block.PUMPKIN);
    }

    private boolean isMarkerOptional(Block block) {
        return block.compare(Block.END_STONE);
    }

    private boolean isConnected(Room a, Room b) {
        return a.connections().contains(b);
    }

    private void carveDoor(int gx, int gy, int dir) {
        int cellX = GRID_ORIGIN_X + gx * CELL_STRIDE;
        int cellZ = GRID_ORIGIN_Z + gy * CELL_STRIDE;

        switch (dir) {
            case 0 -> {
                int gapZ = cellZ - 1;
                int centerX = cellX + WALL_CENTER;
                for (int w = -2; w <= 2; w++)
                    for (int y = DOOR_CARVE_Y; y < DOOR_CARVE_Y + DOOR_HEIGHT; y++)
                        for (int d = -3; d <= 3; d++)
                            instance.setBlock(centerX + w, y, gapZ + d, Block.AIR);
            }
            case 1 -> {
                int gapX = cellX + ROOM_SIZE;
                int centerZ = cellZ + WALL_CENTER;
                for (int w = -2; w <= 2; w++)
                    for (int y = DOOR_CARVE_Y; y < DOOR_CARVE_Y + DOOR_HEIGHT; y++)
                        for (int d = -3; d <= 3; d++)
                            instance.setBlock(gapX + d, y, centerZ + w, Block.AIR);
            }
            case 2 -> {
                int gapZ = cellZ + ROOM_SIZE;
                int centerX = cellX + WALL_CENTER;
                for (int w = -2; w <= 2; w++)
                    for (int y = DOOR_CARVE_Y; y < DOOR_CARVE_Y + DOOR_HEIGHT; y++)
                        for (int d = -3; d <= 3; d++)
                            instance.setBlock(centerX + w, y, gapZ + d, Block.AIR);
            }
            case 3 -> {
                int gapX = cellX - 1;
                int centerZ = cellZ + WALL_CENTER;
                for (int w = -2; w <= 2; w++)
                    for (int y = DOOR_CARVE_Y; y < DOOR_CARVE_Y + DOOR_HEIGHT; y++)
                        for (int d = -3; d <= 3; d++)
                            instance.setBlock(gapX + d, y, centerZ + w, Block.AIR);
            }
        }
    }

    private void placeDoorBlock(int gx, int gy, int dir, Block block) {
        int cellX = GRID_ORIGIN_X + gx * CELL_STRIDE;
        int cellZ = GRID_ORIGIN_Z + gy * CELL_STRIDE;

        int centerX, centerZ;
        switch (dir) {
            case 0 -> { centerX = cellX + WALL_CENTER; centerZ = cellZ - 1; }
            case 1 -> { centerX = cellX + ROOM_SIZE; centerZ = cellZ + WALL_CENTER; }
            case 2 -> { centerX = cellX + WALL_CENTER; centerZ = cellZ + ROOM_SIZE; }
            default -> { centerX = cellX - 1; centerZ = cellZ + WALL_CENTER; }
        }

        for (int dx = -1; dx <= 1; dx++)
            for (int y = DOOR_CARVE_Y; y < DOOR_CARVE_Y + DOOR_HEIGHT; y++)
                for (int dz = -1; dz <= 1; dz++) {
                    instance.setBlock(centerX + dx, y, centerZ + dz, block);
                    lockedDoorBlocks.add(new int[]{centerX + dx, y, centerZ + dz});
                }
    }

    private long pairKey(int x1, int y1, int x2, int y2, int gridSize) {
        long ka = (long) x1 * gridSize + y1;
        long kb = (long) x2 * gridSize + y2;
        return Math.min(ka, kb) * 10000L + Math.max(ka, kb);
    }

    private List<RoomTemplate> getAllTemplates(Room room, RoomShapeHandler handler,
                                              RoomTemplateLoader templates) {
        return switch (room.type()) {
            case SPAWN -> {
                RoomTemplate t = templates.get("Special-Spawn");
                yield t != null ? List.of(t) : List.of();
            }
            case BLOOD -> {
                List<RoomTemplate> list = new ArrayList<>();
                for (String name : new String[]{"Special-Blood-Pillarless", "Special-Blood-Plants", "Special-Blood-Red"}) {
                    RoomTemplate t = templates.get(name);
                    if (t != null) list.add(t);
                }
                yield list;
            }
            case FAIRY -> {
                RoomTemplate t = templates.get("Special-Fairy");
                yield t != null ? List.of(t) : List.of();
            }
            case MINIBOSS -> templates.getByType(RoomType.MINIBOSS);
            case TRAP -> templates.getByType(RoomType.TRAP);
            case PUZZLE -> templates.getByType(RoomType.PUZZLE);
            case NORMAL -> {
                RoomShape shape = handler != null ? handler.shape() : RoomShape.SINGLE;
                yield templates.getByShape(shape);
            }
        };
    }

    private RoomTemplate pickTemplate(Random random, Room room, RoomShapeHandler handler,
                                      RoomTemplateLoader templates, Set<String> used) {
        return switch (room.type()) {
            case SPAWN -> templates.get("Special-Spawn");
            case BLOOD -> pickFromNames(random, templates, used
            );
            case FAIRY -> templates.get("Special-Fairy");
            case MINIBOSS -> templates.pickForType(random, RoomType.MINIBOSS, used);
            case TRAP -> {
                RoomTemplate t = templates.pickForType(random, RoomType.TRAP, used);
                yield t != null ? t : templates.get("Special-Trap-1");
            }
            case PUZZLE -> templates.pickForType(random, RoomType.PUZZLE, used);
            case NORMAL -> {
                if (handler == null) yield templates.pickForShape(random, RoomShape.SINGLE, used);
                yield templates.pickForShape(random, handler.shape(), used);
            }
        };
    }

    private RoomTemplate pickFromNames(Random random, RoomTemplateLoader templates,
                                       Set<String> used) {
        List<String> available = new ArrayList<>();
        for (String name : new String[]{"Special-Blood-Pillarless", "Special-Blood-Plants", "Special-Blood-Red"}) {
            if (!used.contains(name) && templates.get(name) != null) available.add(name);
        }
        if (available.isEmpty()) available.addAll(Arrays.asList("Special-Blood-Pillarless", "Special-Blood-Plants", "Special-Blood-Red"));
        String picked = available.get(random.nextInt(available.size()));
        used.add(picked);
        return templates.get(picked);
    }

    public Pos spawnPosition() {
        Room spawn = generator.spawnRoom();
        if (spawn == null) return new Pos(GRID_ORIGIN_X + 0.5, FLOOR_Y + 6, GRID_ORIGIN_Z + 0.5);

        GridPoint pos = spawn.position();
        double centerX = GRID_ORIGIN_X + pos.x() * CELL_STRIDE + ROOM_SIZE / 2.0;
        double centerZ = GRID_ORIGIN_Z + pos.y() * CELL_STRIDE + ROOM_SIZE / 2.0;
        return new Pos(centerX, FLOOR_Y + 6, centerZ);
    }

    // ── Run / mob spawning ────────────────────────────────────────────────

    private void collectSpawnPoints(Room[][] grid, int gridSize) {
        pendingSpawns.clear();
        totalNormals = 0;
        bossSpawn = null;

        DungeonBalance.MobTemplate[] templates = DungeonBalance.mobTemplates(floor);
        int idx = DungeonBalance.index(floor);
        for (int gx = 0; gx < gridSize; gx++) {
            for (int gy = 0; gy < gridSize; gy++) {
                Room room = grid[gx][gy];
                if (room == null) continue;
                double cx = GRID_ORIGIN_X + gx * CELL_STRIDE + ROOM_SIZE / 2.0;
                double cz = GRID_ORIGIN_Z + gy * CELL_STRIDE + ROOM_SIZE / 2.0;
                Pos spot = findFloorSpot(cx, cz);
                if (spot == null) continue;

                if (room.type() == RoomType.SPAWN || room.type() == RoomType.FAIRY) continue;
                if (room.type() == RoomType.BLOOD) {
                    if (bossSpawn == null) {
                        bossSpawn = new PendingSpawn(spot, room.type(), null);
                    }
                    continue;
                }

                DungeonBalance.MobTemplate template =
                        templates[Math.abs((gx * 31 + gy * 17 + idx * 7) % templates.length)];
                pendingSpawns.add(new PendingSpawn(spot, room.type(), template));
                totalNormals++;
            }
        }
        System.out.printf("[Dungeon] %s spawn plan: %d normal mobs, boss=%s%n",
                floor.shortName(), totalNormals, bossSpawn != null ? "yes" : "no");
    }

    private Pos findFloorSpot(double centerX, double centerZ) {
        int bx = (int) Math.floor(centerX);
        int bz = (int) Math.floor(centerZ);
        int[][] offsets = {
                {0, 0}, {3, 0}, {-3, 0}, {0, 3}, {0, -3},
                {5, 5}, {-5, 5}, {5, -5}, {-5, -5},
                {8, 0}, {-8, 0}, {0, 8}, {0, -8}
        };
        for (int[] off : offsets) {
            int x = bx + off[0];
            int z = bz + off[1];
            for (int y = FLOOR_Y + 6; y >= FLOOR_Y; y--) {
                Block block = instance.getBlock(x, y, z);
                if (block.isAir()) continue;
                if (instance.getBlock(x, y + 1, z).isAir() && instance.getBlock(x, y + 2, z).isAir()) {
                    return new Pos(x + 0.5, y + 1, z + 0.5);
                }
                break;
            }
        }
        return null;
    }

    public void addMember(SkyblockPlayer player) {
        members.put(player.getUuid(), player);
        if (!runStarted) {
            readyPlayers.remove(player.getUuid());
        }
    }

    public void removeMember(SkyblockPlayer player) {
        members.remove(player.getUuid());
        readyPlayers.remove(player.getUuid());
        if (bossBar != null) player.hideBossBar(bossBar);
        checkAllReady();
    }

    public boolean isRunStarted() { return runStarted; }
    public boolean isReady(UUID uuid) { return readyPlayers.contains(uuid); }
    public String bossDisplayName() { return DungeonBalance.bossName(floor); }
    public int totalNormalMobs() { return totalNormals; }

    /** Toggles a party member's ready state and starts the run when everyone is ready. */
    public boolean toggleReady(SkyblockPlayer player) {
        if (runStarted || completed || destroyed) return false;
        if (readyPlayers.contains(player.getUuid())) {
            readyPlayers.remove(player.getUuid());
        } else {
            readyPlayers.add(player.getUuid());
        }
        checkAllReady();
        return readyPlayers.contains(player.getUuid());
    }

    public boolean allMembersReady() {
        boolean any = false;
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline() || p.getInstance() != instance) continue;
            any = true;
            if (!readyPlayers.contains(p.getUuid())) return false;
        }
        return any;
    }

    private void checkAllReady() {
        if (runStarted || completed || destroyed) return;
        boolean all = allMembersReady();
        if (all && !startScheduled) {
            startScheduled = true;
            for (SkyblockPlayer p : members.values()) {
                if (p.isOnline()) {
                    p.sendMessage(text("<green>All players are ready! <gray>Starting dungeon..."));
                    p.playSound(Sound.sound(Key.key("block.note_block.pling"), Sound.Source.PLAYER, 1f, 1f));
                }
            }
            startTask = MinecraftServer.getSchedulerManager()
                    .buildTask(this::startRun)
                    .delay(TaskSchedule.tick(20))
                    .schedule();
        } else if (!all && startScheduled) {
            startScheduled = false;
            if (startTask != null) {
                startTask.cancel();
                startTask = null;
            }
        }
    }

    /** Opens the locked dungeon doors and begins the run. */
    public void startRun() {
        if (runStarted || completed || destroyed) return;
        if (!allMembersReady()) {
            startScheduled = false;
            return;
        }
        runStarted = true;
        startScheduled = false;
        started = true;
        startedAt = System.currentTimeMillis();
        openDoors();

        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            if (p.getOpenInventory() != null) p.closeInventory();
            p.showTitle(Title.title(
                    text("<green><bold>DUNGEON STARTED!"),
                    text("<gray>" + DungeonFloors.displayName(floor.shortName()) + " <dark_gray>- <red>" + DungeonBalance.bossName(floor)),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.sendMessage(text("<green>The dungeon has started! <gray>Clear rooms and find the <red>Blood Room<gray>."));
            p.playSound(Sound.sound(Key.key("block.end_portal.spawn"), Sound.Source.PLAYER, 0.8f, 0.8f));
            if (bossBar != null && bossMob != null && !bossMob.isDead()) p.showBossBar(bossBar);
        }
        System.out.printf("[Dungeon] Run started for %s (%s) with %d players%n",
                floor.shortName(), id, members.size());

        if (runTask == null) {
            runTask = MinecraftServer.getSchedulerManager()
                    .buildTask(this::tickRun)
                    .repeat(TaskSchedule.tick(10))
                    .schedule();
        }
    }

    private void openDoors() {
        for (int[] pos : lockedDoorBlocks) {
            instance.setBlock(pos[0], pos[1], pos[2], Block.AIR);
        }
        lockedDoorBlocks.clear();
    }

    private void placeStartMort() {
        Room spawn = generator.spawnRoom();
        double targetX = GRID_ORIGIN_X + 15.5;
        double targetZ = GRID_ORIGIN_Z + 15.5;
        if (spawn != null) {
            GridPoint pos = spawn.position();
            double centerX = GRID_ORIGIN_X + pos.x() * CELL_STRIDE + ROOM_SIZE / 2.0;
            double centerZ = GRID_ORIGIN_Z + pos.y() * CELL_STRIDE + ROOM_SIZE / 2.0;
            double dx = 0, dz = 0;
            for (Room connected : spawn.connections()) {
                dx += connected.position().x() - pos.x();
                dz += connected.position().y() - pos.y();
            }
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len > 0.001) {
                targetX = centerX + (dx / len) * 7.0;
                targetZ = centerZ + (dz / len) * 7.0;
            } else {
                targetX = centerX;
                targetZ = centerZ;
            }
        }
        Pos mortPos = findFloorSpot(targetX, targetZ);
        if (mortPos == null) {
            Pos sp = spawnPosition();
            mortPos = new Pos(sp.x(), sp.y(), sp.z());
        }
        DungeonMortStartNPC definition = new DungeonMortStartNPC(instance, mortPos, this);
        mortNpcId = definition.id();
        MinecraftServer.getSchedulerManager().buildTask(() -> {
            if (destroyed) return;
            SkyblockNPCManager.registerNPC(new AscentNpc(definition));
        }).delay(TaskSchedule.tick(2)).schedule();
    }

    public void sendWelcome(SkyblockPlayer player) {
        if (completed || destroyed) return;
        String floorName = DungeonFloors.displayName(floor.shortName());
        Component title = text("<red><bold>" + floorName);
        Component subtitle = runStarted
                ? text("<gray>Dungeon in progress <dark_gray>| <gray>Boss: <red>" + DungeonBalance.bossName(floor))
                : text("<gray>Right-click <gold>Mort <gray>to ready up!");
        player.showTitle(Title.title(title, subtitle,
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(2), Duration.ofMillis(500))));
        player.sendMessage(text("<dark_gray>──────────────────────────────"));
        player.sendMessage(text(" <red><bold>THE CATACOMBS"));
        player.sendMessage(text(" <gray>Floor: <white>" + floorName));
        player.sendMessage(text(" <gray>Boss: <red>" + DungeonBalance.bossName(floor)));
        if (runStarted) {
            player.sendMessage(text(" <gray>Clear rooms and find the <red>Blood Room<gray>."));
        } else {
            player.sendMessage(text(" <gray>Right-click <gold>Mort <gray>in the starting room"));
            player.sendMessage(text(" <gray>and click <green>Ready Up <gray>to begin."));
        }
        player.sendMessage(text(" <gray>Use <yellow>/dungeon leave <gray>to abandon the run."));
        player.sendMessage(text("<dark_gray>──────────────────────────────"));
        player.playSound(Sound.sound(Key.key("block.end_portal.spawn"), Sound.Source.PLAYER, 0.8f, 1.2f));
        fun.ascent.skyblock.dungeon.gui.DungeonReadyMenu.giveDungeonOrbIfMissing(player);
        if (bossBar != null && bossMob != null && !bossMob.isDead()) {
            player.showBossBar(bossBar);
        }
    }

    private void tickRun() {
        if (completed || destroyed || !runStarted) return;
        List<SkyblockPlayer> online = new ArrayList<>();
        for (SkyblockPlayer p : members.values()) {
            if (p.isOnline()) online.add(p);
        }
        if (online.isEmpty()) return;

        if (!pendingSpawns.isEmpty()) {
            Iterator<PendingSpawn> it = pendingSpawns.iterator();
            while (it.hasNext()) {
                PendingSpawn ps = it.next();
                if (nearAnyPlayer(ps.pos, online, 26)) {
                    it.remove();
                    spawnNormalMob(ps);
                }
            }
        }

        if (bossSpawn != null && bossMob == null && spawnedBosses == 0) {
            boolean nearBoss = nearAnyPlayer(bossSpawn.pos, online, 22);
            boolean allCleared = pendingSpawns.isEmpty() && killedNormals >= totalNormals;
            if (nearBoss || allCleared) {
                spawnBoss();
            }
        }

        if (bossBar != null && bossMob != null && !bossMob.isDead()) {
            boolean shielded = bossMob.isShielded();
            float max = Math.max(1f, bossMob.baseStat(Stats.HEALTH));
            float progress = shielded ? 1f : Math.max(0f, Math.min(1f, bossMob.getHealth() / max));
            bossBar.progress(progress);
            String masterPrefix = floor.isMasterMode() ? "<dark_purple>Master Mode <dark_gray>| " : "";
            String state = shielded ? " <gray>(Shielded)" : " <gray>- <white>" + Math.round(progress * 100f) + "%";
            bossBar.name(text(masterPrefix + "<red><bold>" + DungeonBalance.bossName(floor) + state));
        }

        // Floor I: Bonzo throws exploding balloons every 5 seconds.
        if (isBonzoFloor() && bossMob != null && !bossMob.isDead()) {
            bossAbilityTimer += 10;
            if (bossAbilityTimer >= 100) {
                bossAbilityTimer = 0;
                throwBonzoBalloon();
            }
        }
    }

    private void throwBonzoBalloon() {
        if (bossSpawn == null) return;
        List<SkyblockPlayer> online = new ArrayList<>();
        for (SkyblockPlayer p : members.values()) {
            if (p.isOnline() && p.getInstance() == instance
                    && p.getPosition().distance(bossSpawn.pos()) <= 22) {
                online.add(p);
            }
        }
        if (online.isEmpty()) return;
        SkyblockPlayer target = online.get(new Random().nextInt(online.size()));
        Pos balloonPos = target.getPosition();
        double damage = DungeonBalance.mobDamage(floor, false) * 1.1;

        for (SkyblockPlayer p : online) {
            p.playSound(Sound.sound(Key.key("entity.firework_rocket.launch"), Sound.Source.PLAYER, 1f, 1.2f));
            p.sendActionBar(text("<red>Bonzo throws a balloon! <gray>Move away!"));
        }
        MinecraftServer.getSchedulerManager().buildTask(() -> {
            if (destroyed || completed || !runStarted) return;
            if (bossMob == null || bossMob.isDead()) return;
            for (SkyblockPlayer p : new ArrayList<>(members.values())) {
                if (!p.isOnline() || p.getInstance() != instance) continue;
                if (p.getPosition().distance(balloonPos) <= 4.0) {
                    p.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 0.9f, 1.2f));
                    p.removeHealth(damage);
                    fun.ascent.skyblock.player.combat.DamageIndicator.spawn(instance,
                            p.getPosition().add(0, 1, 0), damage, false);
                }
            }
            if (instance != null) {
                for (SkyblockPlayer p : members.values()) {
                    if (p.isOnline() && p.getInstance() == instance
                            && p.getPosition().distance(balloonPos) <= 16 && p.getPosition().distance(balloonPos) > 4) {
                        p.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 0.5f, 1.3f));
                    }
                }
            }
        }).delay(TaskSchedule.tick(40)).schedule();
    }

    private boolean nearAnyPlayer(Pos pos, List<SkyblockPlayer> players, double range) {
        double rangeSq = range * range;
        for (SkyblockPlayer p : players) {
            if (p.getInstance() != instance) continue;
            Pos pp = p.getPosition();
            double dx = pp.x() - pos.x();
            double dz = pp.z() - pos.z();
            if (dx * dx + dz * dz <= rangeSq && Math.abs(pp.y() - pos.y()) <= 24) {
                return true;
            }
        }
        return false;
    }

    private void spawnNormalMob(PendingSpawn ps) {
        DungeonBalance.MobTemplate t = ps.template;
        if (t == null) return;
        DungeonMob mob = new DungeonMob(
                t.type(), t.name(),
                DungeonBalance.mobLevel(floor, false),
                DungeonBalance.mobHealth(floor, false),
                DungeonBalance.mobDamage(floor, false),
                DungeonBalance.mobSpeed(floor),
                DungeonBalance.mobXp(floor, false),
                DungeonBalance.mobCoins(floor, false),
                2,
                categoryOf(t.category()),
                false,
                this::handleNormalKilled
        );
        mob.setInstance(instance, ps.pos);
        spawnedMobs.add(mob);
    }

    private void spawnBoss() {
        if (bossSpawn == null || bossMob != null) return;
        spawnedBosses++;
        String bossName = DungeonBalance.bossName(floor);
        EntityType type = DungeonBalance.bossType(floor);

        DungeonMob boss = new DungeonMob(
                type, bossName,
                DungeonBalance.mobLevel(floor, true),
                DungeonBalance.mobHealth(floor, true),
                DungeonBalance.mobDamage(floor, true),
                DungeonBalance.mobSpeed(floor),
                DungeonBalance.mobXp(floor, true),
                DungeonBalance.mobCoins(floor, true),
                120,
                entityTypeToCategory(type),
                true,
                this::handleBossKilled
        );
        bossMob = boss;
        if (floor == DungeonFloor.ENTRANCE) {
            // The Watcher encounter: summons three waves of undead before he can be damaged.
            boss.setShielded(true);
            entranceWave = 0;
            entranceWaveAlive = 0;
        }
        boss.setInstance(instance, bossSpawn.pos);
        spawnedMobs.add(boss);

        String masterPrefix = floor.isMasterMode() ? "<dark_purple>Master Mode <dark_gray>| " : "";
        bossBar = BossBar.bossBar(
                text(masterPrefix + "<red><bold>" + bossName
                        + (boss.isShielded() ? " <gray>(Shielded)" : " <gray>- <white>0%")),
                1f, BossBar.Color.RED, BossBar.Overlay.PROGRESS);

        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showBossBar(bossBar);
            p.showTitle(Title.title(
                    text("<dark_red><bold>BOSS"),
                    text("<red>" + bossName + " <gray>has appeared!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 0.8f, 1f));
        }
        if (floor == DungeonFloor.ENTRANCE) {
            spawnEntranceWave();
        } else if (isBonzoFloor()) {
            spawnBossAdds("Undead Performer", 2, 0.5, 0.7);
        }
        System.out.printf("[Dungeon] Spawned boss %s for %s (%s)%n", bossName, floor.shortName(), id);
    }

    private boolean isBonzoFloor() {
        return floor == DungeonFloor.FLOOR_1 || floor == DungeonFloor.MASTER_1;
    }

    private void spawnBossAdds(String name, int count, double healthMult, double damageMult) {
        if (bossSpawn == null) return;
        Pos base = bossSpawn.pos();
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2 * i) / Math.max(1, count) + Math.PI / 4;
            Pos spot = findFloorSpot(base.x() + Math.cos(angle) * 4.5, base.z() + Math.sin(angle) * 4.5);
            if (spot == null) spot = base;
            EntityType type = i % 2 == 0 ? EntityType.ZOMBIE : EntityType.SKELETON;
            DungeonMob add = new DungeonMob(
                    type, name,
                    DungeonBalance.mobLevel(floor, false),
                    DungeonBalance.mobHealth(floor, false) * healthMult,
                    DungeonBalance.mobDamage(floor, false) * damageMult,
                    DungeonBalance.mobSpeed(floor),
                    DungeonBalance.mobXp(floor, false) * 0.35,
                    DungeonBalance.mobCoins(floor, false),
                    1,
                    MobCategory.UNDEAD,
                    false,
                    null
            );
            add.setInstance(instance, spot);
            spawnedMobs.add(add);
        }
    }

    private void spawnEntranceWave() {
        if (bossSpawn == null) return;
        entranceWave++;
        int count = 3 + entranceWave;
        entranceWaveAlive = 0;
        Pos base = bossSpawn.pos();
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2 * i) / count;
            Pos spot = findFloorSpot(base.x() + Math.cos(angle) * 5.0, base.z() + Math.sin(angle) * 5.0);
            if (spot == null) spot = base;
            EntityType type = i % 2 == 0 ? EntityType.ZOMBIE : EntityType.SKELETON;
            DungeonMob undead = new DungeonMob(
                    type, "Watcher Undead",
                    DungeonBalance.mobLevel(floor, false),
                    DungeonBalance.mobHealth(floor, false) * 0.35,
                    DungeonBalance.mobDamage(floor, false) * 0.6,
                    DungeonBalance.mobSpeed(floor),
                    DungeonBalance.mobXp(floor, false) * 0.3,
                    DungeonBalance.mobCoins(floor, false),
                    1,
                    MobCategory.UNDEAD,
                    false,
                    this::handleEntranceUndeadKilled
            );
            undead.setInstance(instance, spot);
            spawnedMobs.add(undead);
            entranceWaveAlive++;
        }
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.sendMessage(text("<red>The Watcher <gray>summons undead! <white>(Wave " + entranceWave + "/3)"));
            p.sendActionBar(text("<gray>Watcher Undead remaining: <red>" + entranceWaveAlive));
        }
    }

    private void handleEntranceUndeadKilled() {
        entranceWaveAlive--;
        for (SkyblockPlayer p : members.values()) {
            if (p.isOnline() && entranceWaveAlive > 0) {
                p.sendActionBar(text("<gray>Watcher Undead remaining: <red>" + entranceWaveAlive));
            }
        }
        if (entranceWaveAlive > 0) return;
        if (entranceWave < 3) {
            spawnEntranceWave();
            return;
        }
        if (bossMob != null && !bossMob.isDead()) {
            bossMob.setShielded(false);
            for (SkyblockPlayer p : members.values()) {
                if (!p.isOnline()) continue;
                p.sendMessage(text("<red>The Watcher <gray>is now vulnerable! Defeat him!"));
                p.showTitle(Title.title(
                        text("<red><bold>The Watcher is vulnerable!"),
                        text("<gray>Defeat him to clear the dungeon"),
                        Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
                p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 1f, 0.7f));
            }
        }
    }

    private void handleNormalKilled() {
        killedNormals++;
        int remaining = Math.max(0, totalNormals - killedNormals);
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.sendActionBar(text("<gray>Mobs remaining: <red>" + (remaining + (bossMob == null ? 1 : 0))));
        }
        if (killedNormals >= totalNormals) {
            for (SkyblockPlayer p : members.values()) {
                if (!p.isOnline()) continue;
                p.sendMessage(text("<green>All monsters cleared! <gray>Find the <red>Blood Room <gray>and defeat <red>"
                        + DungeonBalance.bossName(floor) + "<gray>!"));
            }
        }
    }

    private void handleBossKilled() {
        if (completed) return;
        // Floor I: Bonzo revives once into his Undead Finale phase.
        if (isBonzoFloor() && !bonzoRevived) {
            bonzoRevived = true;
            bossAbilityTimer = 0;
            bossMob = null;
            for (SkyblockPlayer p : members.values()) {
                if (!p.isOnline()) continue;
                p.showTitle(Title.title(
                        text("<dark_red><bold>UNDEAD FINALE"),
                        text("<red>Bonzo <gray>has revived!"),
                        Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
                p.sendMessage(text("<red>Bonzo <gray>revives! <dark_red>Stronger balloon barrages incoming!"));
                p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 1f, 1.3f));
            }
            MinecraftServer.getSchedulerManager().buildTask(this::spawnBonzoRevived)
                    .delay(TaskSchedule.tick(20)).schedule();
            return;
        }
        if (bossBar != null) {
            for (SkyblockPlayer p : members.values()) {
                if (p.isOnline()) p.hideBossBar(bossBar);
            }
            bossBar = null;
        }
        completeDungeon();
    }

    private void spawnBonzoRevived() {
        if (destroyed || completed || bossSpawn == null) return;
        String bossName = DungeonBalance.bossName(floor);
        DungeonMob boss = new DungeonMob(
                DungeonBalance.bossType(floor), bossName,
                DungeonBalance.mobLevel(floor, true),
                DungeonBalance.mobHealth(floor, true) * 0.75,
                DungeonBalance.mobDamage(floor, true) * 1.25,
                DungeonBalance.mobSpeed(floor) + 8,
                DungeonBalance.mobXp(floor, true),
                DungeonBalance.mobCoins(floor, true),
                120,
                entityTypeToCategory(DungeonBalance.bossType(floor)),
                true,
                this::handleBossKilled
        );
        bossMob = boss;
        boss.setInstance(instance, bossSpawn.pos());
        spawnedMobs.add(boss);
        spawnBossAdds("Undead Performer", 2, 0.5, 0.8);
        for (SkyblockPlayer p : members.values()) {
            if (p.isOnline()) p.showBossBar(bossBar);
        }
    }

    private void completeDungeon() {
        if (completed) return;
        completed = true;
        if (startTask != null) {
            startTask.cancel();
            startTask = null;
        }
        if (runTask != null) {
            runTask.cancel();
            runTask = null;
        }

        long elapsedSeconds = startedAt > 0 ? Math.max(1, (System.currentTimeMillis() - startedAt) / 1000) : 0;
        double xp = DungeonBalance.completionXp(floor);
        double coins = DungeonBalance.completionCoins(floor);
        String floorName = DungeonFloors.displayName(floor.shortName());

        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            SkillRegistry.grantXp(p, SkillType.DUNGEONEERING, xp);
            p.addCoins(coins);
            p.showTitle(Title.title(
                    text("<green><bold>DUNGEON CLEARED!"),
                    text("<gray>" + floorName + " <dark_gray>- <white>" + elapsedSeconds + "s"),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(500))));
            p.playSound(Sound.sound(Key.key("ui.toast.challenge_complete"), Sound.Source.PLAYER, 1f, 1f));
            p.sendMessage(text("<dark_gray>──────────────────────────────"));
            p.sendMessage(text(" <green><bold>DUNGEON CLEARED!"));
            p.sendMessage(text(" <gray>Floor: <white>" + floorName));
            p.sendMessage(text(" <gray>Time: <yellow>" + elapsedSeconds + "s"));
            p.sendMessage(text(" <gray>Rewards: <aqua>+" + (int) xp + " Dungeoneering XP<gray>, <gold>+"
                    + (int) coins + " Coins"));
            p.sendMessage(text("<dark_gray>──────────────────────────────"));
        }
        System.out.printf("[Dungeon] Completed %s (%s) in %ds%n", floor.shortName(), id, elapsedSeconds);

        MinecraftServer.getSchedulerManager().buildTask(() -> {
            String dest = DungeonFloors.findDungeonHubServer();
            if (dest != null) {
                for (SkyblockPlayer p : new ArrayList<>(members.values())) {
                    if (p.isOnline() && p.getInstance() == instance) {
                        try {
                            if (p.getActiveProfile() != null) {
                                ProfileManager.saveProfile(p.getActiveProfile().profileID);
                            }
                        } catch (Exception ignored) {}
                        ProxyTransfer.send(p, dest);
                    }
                }
            }
            MinecraftServer.getSchedulerManager().buildTask(() -> DungeonManager.get().destroyDungeon(id))
                    .delay(TaskSchedule.seconds(3)).schedule();
        }).delay(TaskSchedule.seconds(4)).schedule();
    }

    private static MobCategory categoryOf(String category) {
        if ("SKELETAL".equals(category)) return MobCategory.SKELETAL;
        if ("WITHER".equals(category)) return MobCategory.WITHER;
        return MobCategory.UNDEAD;
    }

    private static MobCategory entityTypeToCategory(EntityType type) {
        if (type == EntityType.SKELETON || type == EntityType.STRAY) return MobCategory.SKELETAL;
        if (type == EntityType.WITHER_SKELETON) return MobCategory.WITHER;
        if (type == EntityType.SPIDER) return MobCategory.ARTHROPOD;
        return MobCategory.UNDEAD;
    }

    public boolean isJoinable() {
        return !destroyed && !completed && members.size() < 5
                && System.currentTimeMillis() - createdAt < 10 * 60 * 1000L;
    }

    public boolean isCompleted() { return completed; }
    public boolean isDestroyed() { return destroyed; }
    public Map<UUID, SkyblockPlayer> members() { return members; }
    public long createdAt() { return createdAt; }

    public void onDestroy() {
        destroyed = true;
        if (startTask != null) {
            startTask.cancel();
            startTask = null;
        }
        if (runTask != null) {
            runTask.cancel();
            runTask = null;
        }
        if (mortNpcId != null) {
            try {
                SkyblockNPCManager.removeNPCbyID(mortNpcId);
            } catch (Exception ignored) {}
            mortNpcId = null;
        }
        if (bossBar != null) {
            for (SkyblockPlayer p : members.values()) {
                if (p.isOnline()) p.hideBossBar(bossBar);
            }
            bossBar = null;
        }
        pendingSpawns.clear();
        spawnedMobs.clear();
        members.clear();
    }

    private record PendingSpawn(Pos pos, RoomType roomType, DungeonBalance.MobTemplate template) {}

    public UUID id() { return id; }
    public DungeonFloor floor() { return floor; }
    public DungeonGenerator generator() { return generator; }
    public InstanceContainer instance() { return instance; }
    public Map<Room, String> roomNameMap() { return roomNameMap; }

    private enum DoorType {
        NORMAL, STARTER, BLOOD, WITHER
    }
}
