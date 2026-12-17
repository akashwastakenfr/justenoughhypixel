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
import net.minestom.server.coordinate.BlockVec;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.EntityType;
import net.minestom.server.event.player.PlayerBlockBreakEvent;
import net.minestom.server.event.player.PlayerBlockInteractEvent;
import net.minestom.server.instance.Chunk;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.LightingChunk;
import net.minestom.server.instance.block.Block;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.timer.Task;
import net.minestom.server.timer.TaskSchedule;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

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

    private static final Block WITHER_DOOR_BLOCK = Block.COAL_BLOCK;
    private static final Block BLOOD_DOOR_BLOCK = Block.RED_TERRACOTTA;
    private static final Block STARTER_DOOR_BLOCK = Block.CHISELED_STONE_BRICKS;

    private final List<DungeonDoor> doors = new ArrayList<>();
    private final Map<BlockVec, DungeonDoor> doorBlockIndex = new HashMap<>();
    private final Map<Room, Object> cellLogical = new HashMap<>();
    private final Map<Room, List<PendingSpawn>> cellSpawns = new HashMap<>();
    private final Map<Object, RoomProgress> roomProgress = new HashMap<>();
    private Room spawnRoomRef;
    private Room bloodRoomRef;
    private boolean bloodEncounterStarted = false;
    private int witherKeys = 0;
    private int bloodKeys = 0;

    // Dedicated boss arena + blood room portal (non-Entrance floors).
    private BossArena arena;
    private Pos bloodRoomPos;
    private Pos portalCenter;
    private final List<BlockVec> portalBlocks = new ArrayList<>();
    private boolean bossPortalOpen = false;
    private boolean arenaEntered = false;
    private Task portalParticleTask;

    private final Set<UUID> readyPlayers = ConcurrentHashMap.newKeySet();
    private Task startTask;
    private String mortNpcId;
    private int totalNormals = 0;
    private int spawnedBosses = 0;
    private int entranceWave = 0;
    private int entranceWaveAlive = 0;
    private boolean bonzoRevived = false;
    private int bossAbilityTimer = 0;
    private int bossPhase = 0;
    private String watcherModifier = null;
    private int spiritAnimalKills = 0;
    private int spiritAnimalTarget = 0;
    private final Set<Integer> pendingGuardianRevives = ConcurrentHashMap.newKeySet();
    private final Set<Integer> pendingTerracottaRevives = ConcurrentHashMap.newKeySet();
    private final List<DungeonMob> bossMinions = new CopyOnWriteArrayList<>();
    private final List<Task> scheduledTasks = new CopyOnWriteArrayList<>();
    private final List<BlockVec> tempHazardBlocks = new CopyOnWriteArrayList<>();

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

    /**
     * Reads a generator grid dimension ("width"/"height") reflectively so the
     * rectangular-floor generator API is used when available while remaining
     * compatible with the older square gridSize() generator.
     */
    private int gridWidth() {
        return readGridDimension("width");
    }

    private int gridHeight() {
        return readGridDimension("height");
    }

    private int readGridDimension(String methodName) {
        try {
            java.lang.reflect.Method m = generator.getClass().getMethod(methodName);
            Object result = m.invoke(generator);
            if (result instanceof Integer i && i > 0) return i;
        } catch (Exception ignored) {}
        return generator.gridSize();
    }

    public void buildWorld(RoomTemplateLoader templates) {
        long start = System.nanoTime();
        Random random = new Random();
        Room[][] grid = generator.grid();
        int width = gridWidth();
        int height = gridHeight();

        // Batch preload ALL chunks needed for the entire dungeon grid
        preloadAllChunks(width, height);

        pasteRooms(random, grid, width, height, templates);
        processDoors(grid, width, height, templates, random);

        // Build the dedicated boss arena far from the room grid (F1-F7 / M1-M7).
        if (floor != DungeonFloor.ENTRANCE) {
            arena = new BossArena(floor);
            arena.build(instance);
        }

        // Invalidate all chunks and recalculate lighting
        invalidateAllChunks(width, height);
        LightingChunk.relight(instance, instance.getChunks());

        collectSpawnPoints(grid, width, height);
        placeStartMort();
        registerDoorListeners();

        long elapsed = System.nanoTime() - start;
        System.out.printf("[Dungeon] Built world for %s (%dx%d) in %.2fms%n",
                floor.shortName(), width, height, elapsed / 1_000_000.0);
    }

    private void preloadAllChunks(int width, int height) {
        int minX = GRID_ORIGIN_X - GAP;
        int maxX = GRID_ORIGIN_X + width * CELL_STRIDE + GAP;
        int minZ = GRID_ORIGIN_Z - GAP;
        int maxZ = GRID_ORIGIN_Z + height * CELL_STRIDE + GAP;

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

    private void invalidateAllChunks(int width, int height) {
        int minX = GRID_ORIGIN_X - GAP;
        int maxX = GRID_ORIGIN_X + width * CELL_STRIDE + GAP;
        int minZ = GRID_ORIGIN_Z - GAP;
        int maxZ = GRID_ORIGIN_Z + height * CELL_STRIDE + GAP;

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
        if (arena != null) {
            for (int cx = arena.minChunkX(); cx <= arena.maxChunkX(); cx++) {
                for (int cz = arena.minChunkZ(); cz <= arena.maxChunkZ(); cz++) {
                    Chunk chunk = instance.getChunk(cx, cz);
                    if (chunk != null) chunk.invalidate();
                }
            }
        }
    }

    private void pasteRooms(Random random, Room[][] grid, int width, int height, RoomTemplateLoader templates) {
        Set<Room> pasted = new HashSet<>();
        Set<String> usedSchems = new HashSet<>();
        LinkedHashMap<Room, RoomShapeHandler> handlers = generator.shapeHandlers();

        for (int gx = 0; gx < width; gx++) {
            for (int gy = 0; gy < height; gy++) {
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
        int width = gridWidth();
        int height = gridHeight();
        boolean[] onEdge = {
                room.position().y() == 0,
                room.position().x() == width - 1,
                room.position().y() == height - 1,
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

    private void processDoors(Room[][] grid, int width, int height, RoomTemplateLoader templates, Random random) {
        Set<Long> processed = new HashSet<>();

        for (int gx = 0; gx < width; gx++) {
            for (int gy = 0; gy < height; gy++) {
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

                    long key = pairKey(gx, gy, ngx, ngy);
                    if (!processed.add(key)) continue;

                    boolean hasNeighbor = ngx >= 0 && ngx < width && ngy >= 0 && ngy < height;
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

                    int[] center = doorCenter(gx, gy, dir);
                    DungeonDoor door = new DungeonDoor(doorType, room, neighbor, center[0], center[1]);
                    Block lockBlock = null;
                    if (doorType == DoorType.WITHER && shouldPlaceWitherBlock(room, neighbor)) {
                        lockBlock = WITHER_DOOR_BLOCK;
                    } else if (doorType == DoorType.BLOOD) {
                        lockBlock = BLOOD_DOOR_BLOCK;
                    } else if (doorType == DoorType.STARTER) {
                        lockBlock = STARTER_DOOR_BLOCK;
                    }
                    if (lockBlock != null) {
                        door.open = false;
                        placeDoorBlock(door, lockBlock);
                    } else {
                        door.open = true;
                    }
                    doors.add(door);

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

    private int[] doorCenter(int gx, int gy, int dir) {
        int cellX = GRID_ORIGIN_X + gx * CELL_STRIDE;
        int cellZ = GRID_ORIGIN_Z + gy * CELL_STRIDE;
        return switch (dir) {
            case 0 -> new int[]{cellX + WALL_CENTER, cellZ - 1};
            case 1 -> new int[]{cellX + ROOM_SIZE, cellZ + WALL_CENTER};
            case 2 -> new int[]{cellX + WALL_CENTER, cellZ + ROOM_SIZE};
            default -> new int[]{cellX - 1, cellZ + WALL_CENTER};
        };
    }

    private void placeDoorBlock(DungeonDoor door, Block block) {
        int centerX = door.centerX;
        int centerZ = door.centerZ;
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = DOOR_CARVE_Y; y < DOOR_CARVE_Y + DOOR_HEIGHT; y++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int x = centerX + dx;
                    int z = centerZ + dz;
                    instance.setBlock(x, y, z, block);
                    door.blocks.add(new int[]{x, y, z});
                    doorBlockIndex.put(new BlockVec(x, y, z), door);
                }
            }
        }
    }

    private long pairKey(int x1, int y1, int x2, int y2) {
        long ka = (long) x1 * 1000L + y1;
        long kb = (long) x2 * 1000L + y2;
        return Math.min(ka, kb) * 10000000L + Math.max(ka, kb);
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

    private void collectSpawnPoints(Room[][] grid, int width, int height) {
        cellSpawns.clear();
        cellLogical.clear();
        roomProgress.clear();
        totalNormals = 0;
        bossSpawn = null;
        spawnRoomRef = null;
        bloodRoomRef = null;
        bloodRoomPos = null;
        bossPortalOpen = false;
        arenaEntered = false;
        portalCenter = null;
        portalBlocks.clear();

        Map<Room, RoomShapeHandler> handlers = generator.shapeHandlers();
        DungeonBalance.MobTemplate[] templates = DungeonBalance.mobTemplates(floor);
        int idx = DungeonBalance.index(floor);

        // First pass: build logical room groups (multi-cell shapes clear together,
        // while special rooms are always their own group).
        for (int gx = 0; gx < width; gx++) {
            for (int gy = 0; gy < height; gy++) {
                Room room = grid[gx][gy];
                if (room == null) continue;
                Object key;
                if (room.type() == RoomType.NORMAL) {
                    RoomShapeHandler handler = handlers.get(room);
                    key = handler != null ? handler : room;
                } else {
                    key = room;
                }
                cellLogical.put(room, key);
                RoomProgress prog = roomProgress.computeIfAbsent(key, RoomProgress::new);
                prog.cells.add(room);
            }
        }

        // Second pass: place spawn points inside each room cell.
        for (int gx = 0; gx < width; gx++) {
            for (int gy = 0; gy < height; gy++) {
                Room room = grid[gx][gy];
                if (room == null) continue;
                double cx = GRID_ORIGIN_X + gx * CELL_STRIDE + ROOM_SIZE / 2.0;
                double cz = GRID_ORIGIN_Z + gy * CELL_STRIDE + ROOM_SIZE / 2.0;
                Pos spot = findFloorSpot(cx, cz, 0);

                if (room.type() == RoomType.SPAWN) {
                    spawnRoomRef = room;
                    continue;
                }
                if (room.type() == RoomType.BLOOD) {
                    bloodRoomRef = room;
                    if (spot != null && bloodRoomPos == null) bloodRoomPos = spot;
                    if (floor == DungeonFloor.ENTRANCE && bossSpawn == null && spot != null) {
                        bossSpawn = new PendingSpawn(spot, room.type(), null, room);
                    }
                    continue;
                }
                if (spot == null) continue;
                if (room.type() == RoomType.FAIRY || room.type() == RoomType.PUZZLE || room.type() == RoomType.TRAP) {
                    continue;
                }

                int seed = gx * 31 + gy * 17 + idx * 7;
                List<PendingSpawn> list = new ArrayList<>();
                if (room.type() == RoomType.MINIBOSS) {
                    DungeonBalance.MobTemplate template = DungeonBalance.minibossFor(floor, seed);
                    list.add(new PendingSpawn(spot, room.type(), template, room));
                } else {
                    int count = floor == DungeonFloor.ENTRANCE ? 1 : 2;
                    for (int i = 0; i < count; i++) {
                        DungeonBalance.MobTemplate template =
                                templates[Math.floorMod(seed + i * 3, templates.length)];
                        Pos pos;
                        if (i == 0) {
                            pos = spot;
                        } else {
                            pos = findFloorSpot(cx, cz, i + 1);
                            if (pos == null || (Math.floor(pos.x()) == Math.floor(spot.x())
                                    && Math.floor(pos.z()) == Math.floor(spot.z()))) {
                                pos = findFloorSpot(cx + (i % 2 == 0 ? 3 : -3), cz + (i % 2 == 0 ? -3 : 3), i + 2);
                            }
                        }
                        if (pos == null) continue;
                        list.add(new PendingSpawn(pos, room.type(), template, room));
                    }
                }
                if (list.isEmpty()) continue;
                cellSpawns.put(room, list);
                Object logical = cellLogical.get(room);
                RoomProgress prog = roomProgress.get(logical);
                if (prog != null) prog.total += list.size();
                totalNormals += list.size();
            }
        }
        // Boss position: The Watcher stays in the Blood Room on Entrance; every
        // other floor uses the dedicated arena far away from the room grid.
        if (floor != DungeonFloor.ENTRANCE) {
            Pos arenaBossSpot = arena != null ? arena.bossSpawn() : null;
            if (arenaBossSpot == null) arenaBossSpot = bloodRoomPos;
            if (arenaBossSpot != null) {
                bossSpawn = new PendingSpawn(arenaBossSpot, RoomType.BLOOD, null, bloodRoomRef);
            }
        }
        if (spawnRoomRef == null) spawnRoomRef = generator.spawnRoom();
        System.out.printf("[Dungeon] %s spawn plan: %d normal mobs, %d locked doors, boss=%s, arena=%s%n",
                floor.shortName(), totalNormals, doors.stream().filter(d -> !d.open).count(),
                bossSpawn != null ? "yes" : "no", arena != null ? "yes" : "no");
    }

    private void activateReachableFrom(Room start) {
        if (start == null) return;
        Deque<Room> queue = new ArrayDeque<>();
        Set<Room> visited = new HashSet<>();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty()) {
            Room room = queue.poll();
            activateCell(room);
            // Multi-cell shapes share one logical room; traverse from every cell
            // of the shape so doors attached to any cell are reachable.
            Object logical = cellLogical.get(room);
            RoomProgress prog = logical != null ? roomProgress.get(logical) : null;
            if (prog != null) {
                for (Room cell : prog.cells) {
                    if (visited.add(cell)) queue.add(cell);
                }
            }
            for (DungeonDoor door : doors) {
                if (!door.open) continue;
                Room next = null;
                if (door.roomA == room) next = door.roomB;
                else if (door.roomB == room) next = door.roomA;
                if (next != null && visited.add(next)) queue.add(next);
            }
        }
    }

    private void activateCell(Room cell) {
        if (cell == null) return;
        Object key = cellLogical.get(cell);
        if (key == null) return;
        RoomProgress prog = roomProgress.get(key);
        if (prog == null || prog.activated) return;
        prog.activated = true;
        if (prog.total == 0) {
            if (cell.type() == RoomType.NORMAL) markRoomCleared(prog);
            return;
        }
        for (Room c : prog.cells) {
            List<PendingSpawn> list = cellSpawns.get(c);
            if (list == null) continue;
            for (PendingSpawn ps : list) {
                spawnNormalMob(ps, prog);
            }
        }
    }

    private void spawnNormalMob(PendingSpawn ps, RoomProgress prog) {
        if (destroyed || completed) return;
        DungeonBalance.MobTemplate t = ps.template;
        if (t == null) return;
        Pos pos = ensureSpawnPos(ps.pos, 0);
        if (pos == null) {
            if (prog != null && prog.total > 0) prog.total--;
            if (prog != null && prog.total <= 0 && prog.activated && prog.alive <= 0) markRoomCleared(prog);
            return;
        }
        boolean mini = ps.roomType == RoomType.MINIBOSS;
        double health = DungeonBalance.mobHealth(floor, false) * (mini ? 2.6 : 1.0);
        double damage = DungeonBalance.mobDamage(floor, false) * (mini ? 1.5 : 1.0);
        int level = DungeonBalance.mobLevel(floor, false) + (mini ? 5 : 0);
        String name = DungeonBalance.STAR + " " + t.name();
        DungeonMob mob = new DungeonMob(
                t.type(), name,
                level,
                health,
                damage,
                DungeonBalance.mobSpeed(floor) + (mini ? 4 : 0),
                DungeonBalance.mobXp(floor, false) * (mini ? 2.5 : 1.0),
                DungeonBalance.mobCoins(floor, false) * (mini ? 2.5 : 1.0),
                mini ? 4 : 2,
                categoryOf(t.category()),
                false,
                () -> handleRoomMobKilled(prog)
        );
        if (prog != null) prog.alive++;
        mob.setInstance(instance, pos);
        spawnedMobs.add(mob);
    }

    private void handleRoomMobKilled(RoomProgress prog) {
        if (destroyed || completed || prog == null || prog.cleared) return;
        prog.alive = Math.max(0, prog.alive - 1);
        if (prog.alive == 0) {
            markRoomCleared(prog);
        } else {
            broadcastRoomStatus();
        }
    }

    private void markRoomCleared(RoomProgress prog) {
        if (prog == null || prog.cleared) return;
        prog.cleared = true;

        DoorType keyType = prog.keyAwarded ? null : frontierKeyType(prog);
        String keyLine = null;
        if (keyType == DoorType.BLOOD) {
            prog.keyAwarded = true;
            bloodKeys++;
            keyLine = "<red>A Blood Key was picked up!";
        } else if (keyType == DoorType.WITHER) {
            prog.keyAwarded = true;
            witherKeys++;
            keyLine = "<yellow>A Wither Key was picked up!";
        }

        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline() || p.getInstance() != instance) continue;
            p.sendMessage(text("<green>Room cleared!"));
            if (keyLine != null) p.sendMessage(text(keyLine));
            p.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 0.6f, 1.2f));
        }
        broadcastRoomStatus();
    }

    /**
     * Finds the type of the next locked door reachable from a cleared room's
     * open area. Main-path rooms drop the key for the next Wither Door (even
     * if a fairy room sits between it and the locked door); the last room
     * before the Blood Room drops a Blood Key. Bonus rooms never drop keys.
     */
    private DoorType frontierKeyType(RoomProgress prog) {
        List<Room> mainPath = generator.mainPath();
        boolean onMainPath = false;
        for (Room cell : prog.cells) {
            if (mainPath.contains(cell)) { onMainPath = true; break; }
        }
        if (!onMainPath) return null;

        Set<Room> visited = new HashSet<>();
        Deque<Room> queue = new ArrayDeque<>();
        for (Room c : prog.cells) {
            if (visited.add(c)) queue.add(c);
        }
        boolean hasBlood = false;
        boolean hasWither = false;
        while (!queue.isEmpty()) {
            Room r = queue.poll();
            for (DungeonDoor door : doors) {
                if (door.open) {
                    Room next = null;
                    if (door.roomA == r) next = door.roomB;
                    else if (door.roomB == r) next = door.roomA;
                    if (next != null && visited.add(next)) {
                        queue.add(next);
                        RoomProgress np = roomProgress.get(cellLogical.get(next));
                        if (np != null) {
                            for (Room cell : np.cells) {
                                if (visited.add(cell)) queue.add(cell);
                            }
                        }
                    }
                } else if (door.roomA == r || door.roomB == r) {
                    if (door.type == DoorType.BLOOD) hasBlood = true;
                    else if (door.type == DoorType.WITHER) hasWither = true;
                }
            }
        }
        if (hasBlood) return DoorType.BLOOD;
        if (hasWither) return DoorType.WITHER;
        return null;
    }

    /**
     * Shows a short dungeon status message via an ActionBar replacement so the
     * player's health/defense/vitality/mana bar is not permanently overwritten.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void sendDungeonActionBar(SkyblockPlayer p, int durationTicks, String mini) {
        if (p == null || !p.isOnline()) return;
        try {
            Class<?> abClass = Class.forName("fun.ascent.skyblock.player.actionbar.ActionBar");
            Object bar = abClass.getMethod("of", UUID.class).invoke(null, p.getUuid());
            Class<?> sectionClass = Class.forName("fun.ascent.skyblock.player.actionbar.ActionBar$Section");
            Object section = null;
            for (String sectionName : new String[]{"VITALITY", "DEFENSE", "HEALTH"}) {
                try {
                    section = Enum.valueOf((Class<Enum>) sectionClass, sectionName);
                    break;
                } catch (Exception ignored) {}
            }
            if (section == null && sectionClass.getEnumConstants().length > 0) {
                section = sectionClass.getEnumConstants()[0];
            }
            if (section != null) {
                abClass.getMethod("addReplacement", sectionClass, String.class, int.class, int.class)
                        .invoke(bar, section, mini, durationTicks, 1);
                try {
                    Class<?> mgr = Class.forName("fun.ascent.skyblock.player.actionbar.ActionBarManager");
                    mgr.getMethod("refreshDisplay", SkyblockPlayer.class).invoke(null, p);
                } catch (Throwable ignored) {}
                return;
            }
        } catch (Throwable ignored) {}
        try { p.sendActionBar(text(mini)); } catch (Throwable ignored2) {}
    }

    private void broadcastRoomStatus() {
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline() || p.getInstance() != instance) continue;
            int remaining = 0;
            for (RoomProgress prog : roomProgress.values()) {
                if (!prog.cleared && prog.total > 0 && prog.activated) remaining += Math.max(0, prog.alive);
            }
            sendDungeonActionBar(p, 50, "<gray>Wither Keys: <white>" + witherKeys
                    + " <dark_gray>| <red>Blood Keys: <white>" + bloodKeys
                    + " <dark_gray>| <gray>Mobs: <yellow>" + remaining);
        }
    }

    private void registerDoorListeners() {
        instance.eventNode().addListener(PlayerBlockInteractEvent.class, event -> {
            if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
            if (!members.containsKey(player.getUuid())) return;
            DungeonDoor door = doorBlockIndex.get(event.getBlockPosition());
            if (door == null || door.open) return;
            event.setCancelled(true);
            tryOpenDoor(player, door);
        });
        instance.eventNode().addListener(PlayerBlockBreakEvent.class, event -> {
            if (!(event.getPlayer() instanceof SkyblockPlayer player)) return;
            if (!members.containsKey(player.getUuid())) return;
            DungeonDoor door = doorBlockIndex.get(event.getBlockPosition());
            if (door == null || door.open) return;
            event.setCancelled(true);
            tryOpenDoor(player, door);
        });
    }

    private void tryOpenDoor(SkyblockPlayer player, DungeonDoor door) {
        if (door == null || door.open) return;
        if (door.type == DoorType.STARTER) {
            sendDungeonActionBar(player, 40, "<red>Ready up with Mort before leaving the starting room!");
            return;
        }
        if (door.type == DoorType.WITHER) {
            if (witherKeys <= 0) {
                String[] lines = {
                        "You need a Wither Key to open this door!",
                        "This is the way.",
                        "That's a door, and I keep the door...there.",
                        "Death awaits you on this path, and everywhere else to be fair.",
                        "If you didn't find the Wither Key yet, it probably means you need to go back!",
                        "Monsters with a star next to their name have Wither Keys...sometimes."
                };
                player.sendMessage(text("<dark_gray>[SKULL] Wither Skull: <gray>" + lines[new Random().nextInt(lines.length)]));
                player.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.8f, 0.9f));
                return;
            }
            witherKeys--;
        } else if (door.type == DoorType.BLOOD) {
            if (bloodKeys <= 0) {
                player.sendMessage(text("<red>You need a Blood Key to open this door!"));
                player.sendMessage(text("<gray>Defeat starred mobs in rooms to find one."));
                player.playSound(Sound.sound(Key.key("entity.villager.no"), Sound.Source.PLAYER, 0.8f, 0.9f));
                return;
            }
            bloodKeys--;
        }
        openDoor(door);
        String openedMsg = door.type == DoorType.BLOOD
                ? "<red>The BLOOD DOOR has been opened!"
                : "<yellow>" + player.getUsername() + " <gray>opened a <dark_gray>WITHER door!";
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline() || p.getInstance() != instance) continue;
            p.sendMessage(text(openedMsg));
            p.playSound(Sound.sound(Key.key("block.iron_door.open"), Sound.Source.PLAYER, 1f, 1f));
            p.playSound(Sound.sound(Key.key("block.stone.break"), Sound.Source.PLAYER, 0.7f, 0.8f));
        }
        broadcastRoomStatus();
    }

    private void openDoor(DungeonDoor door) {
        if (door == null || door.open) return;
        door.open = true;
        for (int[] b : door.blocks) {
            BlockVec vec = new BlockVec(b[0], b[1], b[2]);
            doorBlockIndex.remove(vec);
            instance.setBlock(b[0], b[1], b[2], Block.AIR);
        }
        door.blocks.clear();
        activateReachableFrom(door.roomA);
        activateReachableFrom(door.roomB);
        if (door.type == DoorType.BLOOD) {
            startBloodEncounter();
        }
    }

    private void startBloodEncounter() {
        if (bloodEncounterStarted || destroyed || completed) return;
        bloodEncounterStarted = true;
        if (floor == DungeonFloor.ENTRANCE) {
            spawnBoss();
            return;
        }
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showTitle(Title.title(
                    text("<dark_red><bold>THE WATCHER"),
                    text("<gray>Defeat the undead to open the portal!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 0.8f, 1f));
        }
        sendBossDialogue("The Watcher", watcherIntroLines());
        entranceWave = 0;
        entranceWaveAlive = 0;
        spawnEntranceWave();
    }

    /** Centre of the Blood Room encounter (Watcher waves / portal). */
    private Pos encounterPos() {
        if (bloodRoomPos != null) return bloodRoomPos;
        if (bossSpawn != null) return bossSpawn.pos();
        return spawnPosition();
    }

    /**
     * Opens the portal to the dedicated boss arena in the Blood Room after
     * the Watcher's three undead waves have been defeated.
     */
    private void openBossPortal() {
        if (bossPortalOpen || destroyed || completed || floor == DungeonFloor.ENTRANCE) return;
        Pos base = ensureSpawnPos(encounterPos(), 0);
        if (base == null) base = new Pos(encounterPos().x(), FLOOR_Y + 1, encounterPos().z());
        // The portal is a 2x3 NETHER_PORTAL plane inside an obsidian/bedrock frame.
        int bx = (int) Math.floor(base.x());
        int by = (int) Math.floor(base.y());
        int bz = (int) Math.floor(base.z());

        // Clear space around the portal plane first.
        for (int x = bx - 2; x <= bx + 3; x++) {
            for (int y = by; y <= by + 4; y++) {
                for (int z = bz - 1; z <= bz + 1; z++) {
                    instance.setBlock(x, y, z, Block.AIR);
                }
            }
        }
        // Floor under the portal so it never floats.
        for (int x = bx - 2; x <= bx + 3; x++) {
            for (int z = bz - 1; z <= bz + 1; z++) {
                if (!instance.getBlock(x, by - 1, z).isSolid()) {
                    instance.setBlock(x, by - 1, z, Block.STONE_BRICKS);
                }
            }
        }
        // Obsidian frame: inner portal 2 wide (x=bx..bx+1) x 3 high (y=by..by+2).
        for (int x = bx - 1; x <= bx + 2; x++) {
            instance.setBlock(x, by - 1, bz, Block.OBSIDIAN);
            instance.setBlock(x, by + 3, bz, Block.OBSIDIAN);
        }
        for (int y = by; y <= by + 2; y++) {
            instance.setBlock(bx - 1, y, bz, Block.OBSIDIAN);
            instance.setBlock(bx + 2, y, bz, Block.OBSIDIAN);
        }
        // Top decoration: bedrock corners + gold/chiseled trim.
        instance.setBlock(bx - 1, by + 4, bz, Block.GOLD_BLOCK);
        instance.setBlock(bx + 2, by + 4, bz, Block.GOLD_BLOCK);
        instance.setBlock(bx, by + 4, bz, Block.CHISELED_STONE_BRICKS);
        instance.setBlock(bx + 1, by + 4, bz, Block.CHISELED_STONE_BRICKS);
        instance.setBlock(bx - 1, by + 3, bz, Block.BEDROCK);
        instance.setBlock(bx + 2, by + 3, bz, Block.BEDROCK);

        portalBlocks.clear();
        Block portalBlock = Block.NETHER_PORTAL.withProperty("axis", "x");
        for (int x = bx; x <= bx + 1; x++) {
            for (int y = by; y <= by + 2; y++) {
                instance.setBlock(x, y, bz, portalBlock);
                portalBlocks.add(new BlockVec(x, y, bz));
            }
        }

        portalCenter = new Pos(bx + 1.0, by, bz + 0.5);
        bossPortalOpen = true;
        String bossName = DungeonBalance.bossPhaseName(floor, 0);
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showTitle(Title.title(
                    text("<dark_red><bold>PORTAL OPENED"),
                    text("<gray>Enter the portal to face <red>" + bossName),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(500))));
            p.sendMessage(text("<gray>A portal to <red>" + bossName
                    + " <gray>has opened in the Blood Room."));
            p.playSound(Sound.sound(Key.key("block.end_portal.spawn"), Sound.Source.PLAYER, 1f, 0.8f));
        }
        if (portalParticleTask == null) {
            portalParticleTask = MinecraftServer.getSchedulerManager()
                    .buildTask(this::tickPortalParticles)
                    .repeat(TaskSchedule.tick(10))
                    .schedule();
        }
        System.out.printf("[Dungeon] Boss portal opened for %s (%s) at %d,%d,%d%n",
                floor.shortName(), id, bx, by, bz);
    }

    private void tickPortalParticles() {
        if (!bossPortalOpen || arenaEntered || destroyed || completed || portalCenter == null) {
            if (portalParticleTask != null) {
                portalParticleTask.cancel();
                portalParticleTask = null;
            }
            return;
        }
        Pos center = portalCenter.add(0, 1.0, 0);
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline() || p.getInstance() != instance) continue;
            p.sendPacket(new ParticlePacket(Particle.PORTAL, center, new Vec(0.5, 1.0, 0.2), 0.02f, 16));
            p.playSound(Sound.sound(Key.key("block.portal.ambient"), Sound.Source.PLAYER, 0.35f, 1.2f));
        }
    }

    private void clearPortalBlocks() {
        for (BlockVec vec : new ArrayList<>(portalBlocks)) {
            try {
                instance.setBlock(vec, Block.AIR);
            } catch (Exception ignored) {}
        }
        portalBlocks.clear();
    }

    /** Teleports the whole party to the boss arena and starts the floor boss fight. */
    private void enterBossArena() {
        if (arenaEntered || destroyed || completed) return;
        if (arena == null) {
            // Safety fallback: never leave the party stuck without a boss.
            arena = new BossArena(floor);
            arena.build(instance);
            Pos arenaBoss = arena.bossSpawn();
            bossSpawn = new PendingSpawn(arenaBoss, RoomType.BLOOD, null, bloodRoomRef);
        }
        arenaEntered = true;
        bossPortalOpen = false;
        clearPortalBlocks();
        if (portalParticleTask != null) {
            portalParticleTask.cancel();
            portalParticleTask = null;
        }
        Pos dest = arena.playerSpawn();
        for (SkyblockPlayer p : new ArrayList<>(members.values())) {
            if (!p.isOnline()) continue;
            if (p.getInstance() != instance) {
                p.setInstance(instance, dest);
            } else {
                p.teleport(dest);
            }
            restorePartyVitals(p);
            p.sendMessage(text("<gray>You step through the portal into the boss arena..."));
            p.playSound(Sound.sound(Key.key("block.portal.travel"), Sound.Source.PLAYER, 0.8f, 1f));
            p.playSound(Sound.sound(Key.key("block.end_portal.spawn"), Sound.Source.PLAYER, 0.8f, 1.2f));
            if (isLividFloor()) applyBlindness(p, 320); // 16s opening blindness on Floor V
        }
        System.out.printf("[Dungeon] Party entered boss arena for %s (%s)%n", floor.shortName(), id);
        spawnBoss();
    }

    private void scheduleTask(Runnable action, long delayTicks) {
        final Task[] ref = new Task[1];
        Task task = MinecraftServer.getSchedulerManager()
                .buildTask(() -> {
                    if (ref[0] != null) scheduledTasks.remove(ref[0]);
                    if (destroyed) return;
                    action.run();
                })
                .delay(TaskSchedule.tick((int) Math.max(1, delayTicks)))
                .schedule();
        ref[0] = task;
        scheduledTasks.add(task);
    }

    /** Hypixel-style boss chat line: [BOSS] Speaker: line. */
    private void sendBossDialogue(String speaker, String... lines) {
        if (lines == null) return;
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            for (String line : lines) {
                if (line == null || line.isEmpty()) continue;
                p.sendMessage(text("<red>[BOSS] " + speaker + ": <white>" + line));
            }
        }
    }

    private void sendBossLine(String speaker, String line) {
        sendBossDialogue(speaker, line);
    }

    /** Announces a defeated boss in chat (Hypixel-style skull line). */
    private void announceBossDefeated(String bossName) {
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.sendMessage(text("<gray>\u2620 Defeated <red>" + bossName + "<gray>!"));
            p.playSound(Sound.sound(Key.key("entity.wither.death"), Sound.Source.PLAYER, 0.8f, 1.2f));
        }
    }

    private void applyBlindness(SkyblockPlayer p, int durationTicks) {
        try {
            net.minestom.server.potion.PotionEffect effect =
                    net.minestom.server.potion.PotionEffect.fromKey("minecraft:blindness");
            if (effect == null) effect = net.minestom.server.potion.PotionEffect.fromKey("blindness");
            if (effect != null) {
                p.addEffect(new net.minestom.server.potion.Potion(effect, 0, durationTicks));
            }
        } catch (Throwable ignored) {}
    }

    /** Refreshes HP and mana to full for the party (used when entering the boss arena). */
    private void restorePartyVitals(SkyblockPlayer p) {
        try {
            p.addHealth(Math.max(0, p.maxStat(Stats.HEALTH)));
            p.addMana(Math.max(0, p.maxStat(Stats.INTELLIGENCE)));
        } catch (Throwable ignored) {}
    }

    private String[] watcherIntroLines() {
        return switch (floor) {
            case ENTRANCE -> new String[]{
                    "Congratulations, you made it through the Entrance.",
                    "I have been watching you closely...",
                    "Unfortunately, for now, this is the end of the road.",
                    "I sense many dead spirits eager to return to the living..",
                    "I will bring some of them back. Watch this."
            };
            case FLOOR_1, MASTER_1 -> new String[]{
                    "Ah, you've finally arrived.",
                    "I have been watching you closely since we last met.",
                    "I don't know if you are ready for what's behind this door.",
                    "So I will decide if you are strong enough."
            };
            case FLOOR_2, MASTER_2 -> new String[]{
                    "Ah, we meet again...",
                    "I have done some experiments to develop new abilities for my Skulls.",
                    "Let's see how you handle this!"
            };
            case FLOOR_3, MASTER_3 -> new String[]{
                    "So you made it this far... interesting.",
                    "You are much stronger than I was expecting.",
                    "Not to worry, I recently added a very fine piece to my collection!"
            };
            case FLOOR_4, MASTER_4 -> new String[]{
                    "You've managed to scratch and claw your way here, eh?",
                    "Don't even think about trying to outwit me this time!",
                    "My Watchful Eyes are keeping their...eyes...on you!"
            };
            case FLOOR_5, MASTER_5 -> new String[]{
                    "I'm starting to get tired of seeing you around here...",
                    "This time I've imbued my minions with special properties!",
                    watcherModifierLine()
            };
            case FLOOR_6, MASTER_6 -> new String[]{
                    "Oh.. hello?",
                    "You've arrived too early, I haven't even set up..",
                    "Anyway, let's fight.. I guess."
            };
            case FLOOR_7, MASTER_7 -> new String[]{
                    "Things feel a little more roomy now, eh?",
                    "I've knocked down those pillars to go for a more...open concept.",
                    "Plus I needed to give my new friends some space to roam..."
            };
        };
    }

    private String watcherModifierLine() {
        String[][] modifiers = {
                {"Healthy", "These will be healthier than any summon I've ever created!"},
                {"Golden", "These will be adorned in the finest gold!"},
                {"Stormy", "These will strike thunder from the sky!"},
                {"Boomer", "These will be stubborn and unwilling to change!"},
                {"Speedy", "These will be quick and agile!"},
                {"Stealthy", "These will be kinda hard to see ngl."}
        };
        String[] pick = modifiers[new Random().nextInt(modifiers.length)];
        watcherModifier = pick[0];
        return "[" + pick[0] + "] " + pick[1];
    }

    private String[] watcherSpawnLines() {
        return new String[]{
                "This guy looks like a fighter.",
                "Go and live again!",
                "Not bad.",
                "You'll do.",
                "Go, fight!",
                "Hmmm... this one!",
                "Let's see how you can handle this."
        };
    }

    private static final int[][] SPAWN_OFFSETS = {
            {0, 0}, {3, 0}, {-3, 0}, {0, 3}, {0, -3},
            {4, 4}, {-4, 4}, {4, -4}, {-4, -4},
            {6, 0}, {-6, 0}, {0, 6}, {0, -6},
            {7, 3}, {-7, 3}, {7, -3}, {-7, -3},
            {3, 7}, {-3, 7}, {3, -7}, {-3, -7},
            {9, 0}, {-9, 0}, {0, 9}, {0, -9},
            {8, 5}, {-8, 5}, {8, -5}, {-8, -5},
            {5, 8}, {-5, 8}, {5, -8}, {-5, -8}
    };

    private Pos findFloorSpot(double centerX, double centerZ) {
        return findFloorSpot(centerX, centerZ, 0);
    }

    /**
     * Finds a safe standing position on a solid floor with 2 blocks of air
     * above and clear horizontal neighbours so mobs never spawn inside walls,
     * air or decorative plants/torches.
     */
    private Pos findFloorSpot(double centerX, double centerZ, int variant) {
        int bx = (int) Math.floor(centerX);
        int bz = (int) Math.floor(centerZ);
        int len = SPAWN_OFFSETS.length;
        int start = variant <= 0 ? 1 : 1 + Math.floorMod(variant * 5, len - 1);
        for (int n = 0; n < len; n++) {
            int idx = variant <= 0
                    ? n
                    : (n == len - 1 ? 0 : 1 + Math.floorMod(start - 1 + n, len - 1));
            int[] off = SPAWN_OFFSETS[idx];
            int x = bx + off[0];
            int z = bz + off[1];
            for (int y = FLOOR_Y + 6; y >= FLOOR_Y - 1; y--) {
                Block block = instance.getBlock(x, y, z);
                if (!block.isSolid()) continue;
                if (isStandableAt(x, y + 1, z)) {
                    return new Pos(x + 0.5, y + 1, z + 0.5);
                }
                break;
            }
        }
        return null;
    }

    private boolean isStandableAt(int x, int feetY, int z) {
        if (feetY < -60 || feetY > 200) return false;
        if (!instance.getBlock(x, feetY, z).isAir()) return false;
        if (!instance.getBlock(x, feetY + 1, z).isAir()) return false;
        if (!instance.getBlock(x, feetY - 1, z).isSolid()) return false;
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] s : sides) {
            if (instance.getBlock(x + s[0], feetY, z + s[1]).isSolid()) return false;
            if (instance.getBlock(x + s[0], feetY + 1, z + s[1]).isSolid()) return false;
        }
        return true;
    }

    /** Validates a stored spawn position; relocates it to a safe floor spot if needed. */
    private Pos ensureSpawnPos(Pos preferred, int variant) {
        if (preferred != null) {
            int bx = (int) Math.floor(preferred.x());
            int by = (int) Math.floor(preferred.y());
            int bz = (int) Math.floor(preferred.z());
            if (isStandableAt(bx, by, bz)) {
                return new Pos(bx + 0.5, by, bz + 0.5);
            }
            Pos fallback = findFloorSpot(preferred.x(), preferred.z(), variant);
            if (fallback != null) return fallback;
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
    public String bossDisplayName() {
        if (bossMob != null && !bossMob.isDead()) {
            return isLividFloor() ? "Livid" : DungeonBalance.bossPhaseName(floor, bossPhase);
        }
        return DungeonBalance.bossOverviewName(floor);
    }
    public int totalNormalMobs() { return totalNormals; }

    /** Toggles a party member's ready state and starts the run when everyone is ready. */
    public boolean toggleReady(SkyblockPlayer player) {
        if (runStarted || completed || destroyed) return false;
        boolean nowReady;
        if (readyPlayers.contains(player.getUuid())) {
            readyPlayers.remove(player.getUuid());
            nowReady = false;
        } else {
            readyPlayers.add(player.getUuid());
            nowReady = true;
        }
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            if (nowReady) {
                p.sendMessage(text("<green>" + player.getUsername() + " <yellow>is now ready!"));
            } else {
                p.sendMessage(text("<yellow>" + player.getUsername() + " <gray>is no longer ready."));
            }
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
                    p.sendMessage(text("<yellow>Starting in 1 second."));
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
        openStarterDoors();
        activateReachableFrom(spawnRoomRef != null ? spawnRoomRef : generator.spawnRoom());
        broadcastRoomStatus();

        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            if (p.getOpenInventory() != null) p.closeInventory();
            p.showTitle(Title.title(
                    text("<red><bold>" + DungeonFloors.displayName(floor.shortName())),
                    text("<gray>Clear the dungeon and defeat <red>" + DungeonBalance.bossOverviewName(floor)),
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

    private void openStarterDoors() {
        for (DungeonDoor door : doors) {
            if (door.type != DoorType.STARTER || door.open) continue;
            door.open = true;
            for (int[] b : door.blocks) {
                doorBlockIndex.remove(new BlockVec(b[0], b[1], b[2]));
                instance.setBlock(b[0], b[1], b[2], Block.AIR);
            }
            door.blocks.clear();
        }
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
                ? text("<gray>Dungeon in progress <dark_gray>| <gray>Boss: <red>" + bossDisplayName())
                : text("<gray>Right-click <gold>Mort <gray>to ready up!");
        player.showTitle(Title.title(title, subtitle,
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(2), Duration.ofMillis(500))));
        player.sendMessage(text("<dark_gray>------------------------------------------------"));
        player.sendMessage(text(" <red><bold>THE CATACOMBS"));
        player.sendMessage(text(" <gray>Floor: <white>" + floorName));
        player.sendMessage(text(" <gray>Boss: <red>" + DungeonBalance.bossOverviewName(floor)));
        if (runStarted) {
            player.sendMessage(text(" <gray>Clear rooms and find the <red>Blood Room<gray>."));
        } else {
            player.sendMessage(text(" <gray>Right-click <gold>Mort <gray>in the starting room"));
            player.sendMessage(text(" <gray>and click <green>Ready Up <gray>to begin."));
        }
        player.sendMessage(text(" <gray>Use <yellow>/dungeon leave <gray>to abandon the run."));
        player.sendMessage(text("<dark_gray>------------------------------------------------"));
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

        // Fallback: activate the room a player is standing in (handles any room
        // entered through an open doorway or edge case in BFS activation).
        Room[][] grid = generator.grid();
        int width = gridWidth();
        int height = gridHeight();
        for (SkyblockPlayer p : online) {
            if (p.getInstance() != instance) continue;
            Pos pp = p.getPosition();
            int gx = (int) Math.floor((pp.x() - GRID_ORIGIN_X) / CELL_STRIDE);
            int gy = (int) Math.floor((pp.z() - GRID_ORIGIN_Z) / CELL_STRIDE);
            if (gx < 0 || gx >= width || gy < 0 || gy >= height) continue;
            Room cell = grid[gx][gy];
            if (cell == null) continue;
            if (!cellLogical.containsKey(cell)) continue;
            // Only activate cells belonging to rooms that are actually reachable.
            Object key = cellLogical.get(cell);
            RoomProgress prog = roomProgress.get(key);
            if (prog != null && !prog.activated) {
                activateCell(cell);
            }
            if (cell.type() == RoomType.BLOOD && !bloodEncounterStarted) {
                startBloodEncounter();
            }
        }

        // Portal detection: stepping into the Blood Room portal teleports the
        // whole party to the dedicated arena and starts the floor boss fight.
        if (bossPortalOpen && !arenaEntered && portalCenter != null) {
            for (SkyblockPlayer p : online) {
                if (p.getInstance() != instance) continue;
                Pos pp = p.getPosition();
                if (Math.abs(pp.x() - portalCenter.x()) <= 1.2
                        && Math.abs(pp.z() - portalCenter.z()) <= 0.9
                        && pp.y() >= portalCenter.y() - 0.6
                        && pp.y() <= portalCenter.y() + 3.4) {
                    enterBossArena();
                    break;
                }
            }
        }

        if (bossMob != null && !bossMob.isDead() && !destroyed) {
            if (isProfessorFloor() && bossPhase == 1
                    && bossMob.getHealth() <= bossMob.baseStat(Stats.HEALTH) * 0.25f) {
                onProfessorPhase3();
            }
            updateBossBar();
            tickBossAbilities();
        }
    }

    private void updateBossBar() {
        if (bossBar == null || bossMob == null) return;
        String masterPrefix = floor.isMasterMode() ? "<dark_purple>Master Mode <dark_gray>| " : "";
        if (isLividFloor()) {
            // Hypixel hides Livid's health on the boss bar.
            bossBar.progress(1f);
            bossBar.name(text(masterPrefix + "<red><bold>Livid"));
            return;
        }
        boolean shielded = bossMob.isShielded();
        float max = Math.max(1f, bossMob.baseStat(Stats.HEALTH));
        float progress = shielded ? 1f : Math.max(0f, Math.min(1f, bossMob.getHealth() / max));
        bossBar.progress(progress);
        String state = shielded ? " <gray>(Shielded)" : " <gray>- <white>" + Math.round(progress * 100f) + "%";
        String name = DungeonBalance.bossPhaseName(floor, bossPhase);
        bossBar.name(text(masterPrefix + "<red><bold>" + name + state));
    }

    private void tickBossAbilities() {
        bossAbilityTimer += 10;
        if (isBonzoFloor()) {
            int interval = bonzoRevived ? 70 : 100;
            if (bossAbilityTimer >= interval) {
                bossAbilityTimer = 0;
                throwBonzoBalloon();
            }
        } else if (isThornFloor()) {
            // Floor IV / M4: random green/orange ground circles + knockback hazard.
            if (bossAbilityTimer >= 60) {
                bossAbilityTimer = 0;
                triggerThornGroundHazards();
            }
        } else if (isProfessorFloor() && bossPhase == 2) {
            // Floor III / M3 phase 3: TNT Rain + Giga Heal.
            if (bossAbilityTimer >= 60) {
                bossAbilityTimer = 0;
                triggerProfessorStrike();
            }
        } else if (isSadanFloor() && bossPhase >= 2) {
            // Floor VI / M6: Sadan's Giant Sword phase.
            if (bossAbilityTimer >= 80) {
                bossAbilityTimer = 0;
                triggerGiantSword();
            }
        } else if (isWitherLordsFloor()) {
            // Floor VII / M7: Wither Lords strike abilities.
            if (bossAbilityTimer >= 80) {
                bossAbilityTimer = 0;
                triggerWitherLordStrike();
            }
        }
    }

    private List<SkyblockPlayer> onlineInInstance() {
        List<SkyblockPlayer> list = new ArrayList<>();
        for (SkyblockPlayer p : members.values()) {
            if (p.isOnline() && p.getInstance() == instance) list.add(p);
        }
        return list;
    }

    /**
     * Floor IV / M4: random ground circles — green heals allies inside, orange
     * burns enemies for 5% max HP per second for 3 seconds (plus light knockback).
     */
    private void triggerThornGroundHazards() {
        List<SkyblockPlayer> targets = onlineInInstance();
        if (targets.isEmpty()) return;
        Pos center = arena != null ? arena.center()
                : (bossSpawn != null ? bossSpawn.pos() : targets.get(0).getPosition());
        double baseY = bossSpawn != null ? bossSpawn.pos().y() : targets.get(0).getPosition().y();
        Random rnd = new Random();
        for (SkyblockPlayer p : targets) {
            sendDungeonActionBar(p, 30, "<red>Thorn's spirit circles appear! <gray>Green heals, orange burns!");
            p.playSound(Sound.sound(Key.key("block.fire.ambient"), Sound.Source.PLAYER, 0.8f, 1f));
            p.playSound(Sound.sound(Key.key("block.amethyst_block.chime"), Sound.Source.PLAYER, 0.6f, 1.4f));
        }
        for (int k = 0; k < 2; k++) {
            boolean healing = k == 0;
            double angle = rnd.nextDouble() * Math.PI * 2;
            double dist = 5 + rnd.nextDouble() * 9;
            double cx = Math.max(BossArena.CENTER_X - 17, Math.min(BossArena.CENTER_X + 17, center.x() + Math.cos(angle) * dist));
            double cz = Math.max(BossArena.CENTER_Z - 17, Math.min(BossArena.CENTER_Z + 17, center.z() + Math.sin(angle) * dist));
            spawnGroundCircle(new Pos(cx, baseY, cz), healing, 3.2);
        }
    }

    private void spawnGroundCircle(Pos center, boolean healing, double radius) {
        Particle particle = healing ? Particle.HAPPY_VILLAGER : Particle.FLAME;
        for (int pulse = 0; pulse < 3; pulse++) {
            final int pulseIndex = pulse;
            scheduleTask(() -> {
                if (destroyed || completed) return;
                sendCircleParticles(center, radius, particle, 20);
                for (SkyblockPlayer p : onlineInInstance()) {
                    Pos pp = p.getPosition();
                    double dx = pp.x() - center.x();
                    double dz = pp.z() - center.z();
                    if (dx * dx + dz * dz > radius * radius) continue;
                    if (Math.abs(pp.y() - center.y()) > 3.0) continue;
                    double maxHp = Math.max(20.0, p.maxStat(Stats.HEALTH));
                    if (healing) {
                        double heal = maxHp * 0.05;
                        p.addHealth(heal);
                        p.playSound(Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.PLAYER, 0.5f, 1.6f));
                    } else {
                        double dmg = maxHp * 0.05;
                        if (pulseIndex == 0) {
                            double len = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
                            p.setVelocity(new Vec((dx / len) * 0.45, 0.3, (dz / len) * 0.45));
                        }
                        p.removeHealth(dmg);
                        p.playSound(Sound.sound(Key.key("entity.player.hurt_on_fire"), Sound.Source.PLAYER, 0.6f, 1.1f));
                        fun.ascent.skyblock.player.combat.DamageIndicator.spawn(instance,
                                p.getPosition().add(0, 1, 0), dmg, false);
                    }
                }
            }, pulse * 20L + 1L);
        }
    }

    private void sendCircleParticles(Pos center, double radius, Particle particle, int points) {
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline() || p.getInstance() != instance) continue;
            for (int i = 0; i < points; i++) {
                double angle = (Math.PI * 2.0 * i) / points;
                Pos pos = new Pos(center.x() + Math.cos(angle) * radius, center.y() + 0.15, center.z() + Math.sin(angle) * radius);
                p.sendPacket(new ParticlePacket(particle, pos, Vec.ZERO, 0.0f, 1));
            }
        }
    }

    private void triggerGiantSword() {
        List<SkyblockPlayer> targets = onlineInInstance();
        if (targets.isEmpty()) return;
        SkyblockPlayer target = targets.get(new Random().nextInt(targets.size()));
        Pos strikePos = target.getPosition();
        double damage = DungeonBalance.mobDamage(floor, true) * 1.25;
        sendBossLine("Sadan", "Feel the weight of my Giant Sword!");
        for (SkyblockPlayer p : targets) {
            sendDungeonActionBar(p, 30, "<red>Giant Sword incoming! <gray>Move away!");
            p.playSound(Sound.sound(Key.key("entity.iron_golem.attack"), Sound.Source.PLAYER, 1f, 0.8f));
        }
        scheduleTask(() -> {
            if (destroyed || completed) return;
            if (bossMob == null || bossMob.isDead()) return;
            for (SkyblockPlayer p : onlineInInstance()) {
                Pos pp = p.getPosition();
                double dx = pp.x() - strikePos.x();
                double dz = pp.z() - strikePos.z();
                if (dx * dx + dz * dz <= 4.5 * 4.5 && Math.abs(pp.y() - strikePos.y()) <= 4) {
                    double len = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
                    p.setVelocity(new Vec((dx / len) * 0.9, 0.5, (dz / len) * 0.9));
                    p.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 1f, 0.9f));
                    p.removeHealth(damage);
                    fun.ascent.skyblock.player.combat.DamageIndicator.spawn(instance,
                            p.getPosition().add(0, 1, 0), damage, false);
                }
            }
        }, 30);
    }

    private void triggerWitherLordStrike() {
        List<SkyblockPlayer> targets = onlineInInstance();
        if (targets.isEmpty()) return;
        SkyblockPlayer target = targets.get(new Random().nextInt(targets.size()));
        Pos strikePos = target.getPosition();
        String[] lines = switch (Math.floorMod(bossPhase, 4)) {
            case 0 -> new String[]{"Maxor", "Feel the withering beam of Maxor!", "entity.wither.shoot"};
            case 1 -> new String[]{"Storm", "Storm calls down the thunder!", "entity.lightning_bolt.thunder"};
            case 2 -> new String[]{"Goldor", "Goldor slams the arena!", "entity.iron_golem.attack"};
            default -> new String[]{"Necron", "Necron unleashes the wither flames!", "entity.wither.shoot"};
        };
        double damage = DungeonBalance.mobDamage(floor, true) * 1.15;
        sendBossLine(lines[0], lines[1]);
        for (SkyblockPlayer p : targets) {
            sendDungeonActionBar(p, 30, "<red>" + lines[0] + "'s attack incoming! <gray>Move away!");
            p.playSound(Sound.sound(Key.key(lines[2]), Sound.Source.PLAYER, 1f, 1f));
        }
        scheduleTask(() -> {
            if (destroyed || completed) return;
            if (bossMob == null || bossMob.isDead()) return;
            for (SkyblockPlayer p : onlineInInstance()) {
                Pos pp = p.getPosition();
                double dx = pp.x() - strikePos.x();
                double dz = pp.z() - strikePos.z();
                if (dx * dx + dz * dz <= 4.0 * 4.0 && Math.abs(pp.y() - strikePos.y()) <= 4) {
                    double len = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
                    p.setVelocity(new Vec((dx / len) * 0.7, 0.45, (dz / len) * 0.7));
                    p.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 0.9f, 1.1f));
                    p.removeHealth(damage);
                    fun.ascent.skyblock.player.combat.DamageIndicator.spawn(instance,
                            p.getPosition().add(0, 1, 0), damage, false);
                }
            }
        }, 30);
    }

    private void throwBonzoBalloon() {
        if (bossSpawn == null) return;
        List<SkyblockPlayer> online = new ArrayList<>();
        Pos origin = bossMob != null && bossMob.getInstance() == instance ? bossMob.getPosition() : bossSpawn.pos();
        for (SkyblockPlayer p : members.values()) {
            if (p.isOnline() && p.getInstance() == instance
                    && p.getPosition().distance(origin) <= 40) {
                online.add(p);
            }
        }
        if (online.isEmpty()) return;
        SkyblockPlayer target = online.get(new Random().nextInt(online.size()));
        Pos balloonPos = target.getPosition();
        double damage = DungeonBalance.mobDamage(floor, false) * 1.1;

        String[] balloonLines = {
                "All I have are positive thoughts.",
                "Do you want a balloon?",
                "Run, run, run, RUN!",
                "Weeeeeeeee"
        };
        sendBossLine("Bonzo", balloonLines[new Random().nextInt(balloonLines.length)]);
        for (SkyblockPlayer p : online) {
            p.playSound(Sound.sound(Key.key("entity.firework_rocket.launch"), Sound.Source.PLAYER, 1f, 1.2f));
            sendDungeonActionBar(p, 30, "<red>Bonzo throws a balloon! <gray>Move away!");
        }
        scheduleTask(() -> {
            if (destroyed || completed) return;
            if (bossMob == null || bossMob.isDead()) return;
            for (SkyblockPlayer p : new ArrayList<>(members.values())) {
                if (!p.isOnline() || p.getInstance() != instance) continue;
                if (p.getPosition().distance(balloonPos) <= 4.0) {
                    p.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 0.9f, 1.2f));
                    p.removeHealth(damage);
                    fun.ascent.skyblock.player.combat.DamageIndicator.spawn(instance,
                            p.getPosition().add(0, 1, 0), damage, false);
                } else if (p.getPosition().distance(balloonPos) <= 16) {
                    p.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 0.5f, 1.3f));
                }
            }
        }, 40);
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

    // ── Boss encounters ───────────────────────────────────────────────────

    private boolean isBonzoFloor() {
        return floor == DungeonFloor.FLOOR_1 || floor == DungeonFloor.MASTER_1;
    }

    private boolean isScarfFloor() {
        return floor == DungeonFloor.FLOOR_2 || floor == DungeonFloor.MASTER_2;
    }

    private boolean isProfessorFloor() {
        return floor == DungeonFloor.FLOOR_3 || floor == DungeonFloor.MASTER_3;
    }

    private boolean isThornFloor() {
        return floor == DungeonFloor.FLOOR_4 || floor == DungeonFloor.MASTER_4;
    }

    private boolean isLividFloor() {
        return floor == DungeonFloor.FLOOR_5 || floor == DungeonFloor.MASTER_5;
    }

    private boolean isSadanFloor() {
        return floor == DungeonFloor.FLOOR_6 || floor == DungeonFloor.MASTER_6;
    }

    private boolean isWitherLordsFloor() {
        return floor == DungeonFloor.FLOOR_7 || floor == DungeonFloor.MASTER_7;
    }

    private DungeonMob createBossMob(EntityType type, String name, double healthMult, double damageMult,
                                     boolean shielded, double speedBonus) {
        DungeonMob boss = new DungeonMob(
                type, name,
                DungeonBalance.mobLevel(floor, true),
                DungeonBalance.mobHealth(floor, true) * healthMult,
                DungeonBalance.mobDamage(floor, true) * damageMult,
                DungeonBalance.mobSpeed(floor) + speedBonus,
                DungeonBalance.mobXp(floor, true),
                DungeonBalance.mobCoins(floor, true),
                120,
                entityTypeToCategory(type),
                true,
                this::handleBossKilled
        );
        boss.setShielded(shielded);
        return boss;
    }

    private void placeBossMob(DungeonMob boss, Pos preferredPos) {
        Pos safe = ensureSpawnPos(preferredPos, 0);
        if (safe == null) safe = preferredPos;
        bossMob = boss;
        boss.setInstance(instance, safe);
        spawnedMobs.add(boss);
        // Never leave a boss dead on spawn (guards against bad floor spots).
        if (boss.isDead() || boss.getHealth() <= 0f) {
            try {
                boss.setHealth(boss.baseStat(Stats.HEALTH));
            } catch (Exception ignored) {}
        }
    }

    private Pos minionSpot(int index, int count, double radius) {
        Pos base = bossSpawn != null ? bossSpawn.pos() : encounterPos();
        if (arena != null && arena.isInside(base)) {
            return arena.ringSpot(index, count, radius);
        }
        double angle = (Math.PI * 2.0 * index) / Math.max(1, count) + Math.PI / 4.0;
        return new Pos(base.x() + Math.cos(angle) * radius, base.y(), base.z() + Math.sin(angle) * radius);
    }

    private Pos resolveMinionSpot(Pos preferred, int variant) {
        Pos safe = ensureSpawnPos(preferred, variant);
        if (safe != null) return safe;
        if (bossSpawn != null) {
            Pos center = ensureSpawnPos(bossSpawn.pos(), 0);
            if (center != null) return center;
            return bossSpawn.pos();
        }
        return preferred;
    }

    private DungeonMob spawnBossMinion(EntityType type, String name, Pos pos,
                                       double healthMult, double damageMult, boolean shielded,
                                       boolean trackInMinionList, boolean gatesPhase, Runnable extraOnKill) {
        if (destroyed || completed) return null;
        Pos safe = resolveMinionSpot(pos, Math.abs(name.hashCode()));
        DungeonMob mob = new DungeonMob(
                type, name,
                DungeonBalance.mobLevel(floor, false),
                DungeonBalance.mobHealth(floor, false) * healthMult,
                DungeonBalance.mobDamage(floor, false) * damageMult,
                DungeonBalance.mobSpeed(floor),
                DungeonBalance.mobXp(floor, false) * 0.4,
                DungeonBalance.mobCoins(floor, false),
                2,
                entityTypeToCategory(type),
                false,
                () -> {
                    if (extraOnKill != null) {
                        try { extraOnKill.run(); } catch (Exception ignored) {}
                    }
                    if (gatesPhase) handleBossMinionKilled();
                }
        );
        mob.setShielded(shielded);
        mob.setInstance(instance, safe);
        spawnedMobs.add(mob);
        if (trackInMinionList) bossMinions.add(mob);
        return mob;
    }

    private void clearBossMinions() {
        for (DungeonMob m : new ArrayList<>(bossMinions)) {
            if (m == null || m.isRemoved()) continue;
            try { m.remove(); } catch (Exception ignored) {}
        }
        bossMinions.clear();
    }

    private void hideBossBar() {
        if (bossBar == null) return;
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            try { p.hideBossBar(bossBar); } catch (Exception ignored) {}
        }
        bossBar = null;
    }

    private void handleBossMinionKilled() {
        if (destroyed || completed) return;
        bossMinions.removeIf(m -> m == null || m.isDead() || m.isRemoved());
        if (!bossMinions.isEmpty()) return;
        if (bossMob == null || bossMob.isDead() || bossMob.isRemoved()) return;
        if (isScarfFloor() && bossPhase == 0) {
            onScarfStudentsDefeated();
        } else if (isScarfFloor() && bossPhase == 1) {
            onScarfUndeadDefeated();
        } else if (isProfessorFloor() && bossPhase == 0) {
            onProfessorBarrierBroken();
        } else if (isThornFloor() && bossPhase == 0) {
            onSpiritAnimalsWaveCleared();
        } else if (isThornFloor() && bossPhase == 1) {
            onSpiritBearDefeated();
        } else if (isSadanFloor() && bossPhase == 0) {
            onTerracottaPhaseCleared();
        } else if (isSadanFloor() && bossPhase == 1) {
            onSadanGiantsDefeated();
        }
    }

    private void spawnBoss() {
        if (bossSpawn == null || bossMob != null || destroyed || completed) return;
        spawnedBosses++;
        bossPhase = 0;
        if (isWitherLordsFloor()) {
            spawnWitherLord(0);
            System.out.printf("[Dungeon] Spawned Wither Lords for %s (%s)%n", floor.shortName(), id);
            return;
        }
        String bossName = DungeonBalance.bossPhaseName(floor, 0);
        if (isLividFloor()) {
            lividRealName = LIVID_COLORS[new Random().nextInt(LIVID_COLORS.length)] + "Livid";
            bossName = lividRealName;
        }
        EntityType type = DungeonBalance.bossType(floor);
        boolean shielded = floor == DungeonFloor.ENTRANCE || isScarfFloor()
                || isProfessorFloor() || isThornFloor() || isSadanFloor();
        if (floor == DungeonFloor.ENTRANCE) {
            entranceWave = 0;
            entranceWaveAlive = 0;
        }
        DungeonMob boss = createBossMob(type, bossName, 1.0, 1.0, shielded, 0);
        placeBossMob(boss, bossSpawn.pos());

        String masterPrefix = floor.isMasterMode() ? "<dark_purple>Master Mode <dark_gray>| " : "";
        String barName = isLividFloor() ? DungeonBalance.bossPhaseName(floor, 0) : bossName;
        String barSuffix = isLividFloor() ? "" : (boss.isShielded() ? " <gray>(Shielded)" : " <gray>- <white>0%");
        bossBar = BossBar.bossBar(
                text(masterPrefix + "<red><bold>" + barName + barSuffix),
                1f, BossBar.Color.RED, BossBar.Overlay.PROGRESS);

        String plainName = DungeonBalance.bossPhaseName(floor, 0);
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showBossBar(bossBar);
            p.showTitle(Title.title(
                    text("<dark_red><bold>" + plainName.toUpperCase()),
                    text("<red>" + plainName + " <gray>has appeared!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 0.8f, 1f));
        }
        sendBossIntroLines();

        if (floor == DungeonFloor.ENTRANCE) {
            spawnEntranceWave();
        } else if (isBonzoFloor()) {
            spawnBossAdds("Undead Performer", 2, 0.5, 0.7);
        } else if (isScarfFloor()) {
            spawnScarfStudents();
        } else if (isProfessorFloor()) {
            spawnProfessorGuardians();
        } else if (isThornFloor()) {
            spawnSpiritAnimals();
        } else if (isLividFloor()) {
            spawnLividClones();
        } else if (isSadanFloor()) {
            spawnTerracottaGiants();
        }
        System.out.printf("[Dungeon] Spawned boss %s for %s (%s)%n", bossName, floor.shortName(), id);
    }

    private void sendBossIntroLines() {
        switch (floor) {
            case ENTRANCE -> sendBossDialogue("The Watcher", watcherIntroLines());
            case FLOOR_1, MASTER_1 -> sendBossDialogue("Bonzo",
                    "Gratz for making it this far, but I'm basically unbeatable.",
                    "I don't even need to fight, this is the life!",
                    "I can summon lots of undead! Check this out.");
            case FLOOR_2, MASTER_2 -> sendBossDialogue("Scarf",
                    "This is where the journey ends for you, Adventurers.",
                    "The last few who tried fighting me are now in those Crypts.",
                    "If you can beat my Undeads, I'll personally grant you the privilege to replace them.",
                    "ARISE, MY CREATIONS!");
            case FLOOR_3, MASTER_3 -> sendBossDialogue("The Professor",
                    "I was burdened with terrible news recently...",
                    "My most talented student...",
                    "I'll show you real power!");
            case FLOOR_4, MASTER_4 -> sendBossDialogue("Thorn",
                    "Welcome Adventurers! I am Thorn, the Spirit! And host of the Vegan Trials!",
                    "My Arena is the most entertaining place in all the Catacombs!",
                    "Today you'll be our spectacle.",
                    "Dance! Dance with my Spirit animals! And may you perish in a delightful way!");
            case FLOOR_5, MASTER_5 -> sendBossDialogue("Livid",
                    "Welcome, you arrived right on time.",
                    "I am Livid, the Master of Shadows.",
                    "Let's see if you can figure out which one of us is real!");
            case FLOOR_6, MASTER_6 -> sendBossDialogue("Sadan",
                    "So you made it all the way here... Now you wish to defy me?",
                    "The audacity! I have been the ruler of these floors for a hundred years!",
                    "I am the bridge between this realm and the world below! You shall not pass!");
            case FLOOR_7, MASTER_7 -> { /* handled by spawnWitherLord */ }
        }
    }

    private void sendBossWinDialogue() {
        switch (floor) {
            case ENTRANCE -> sendBossLine("The Watcher", "You have proven yourself. You may pass.");
            case FLOOR_1, MASTER_1 -> sendBossDialogue("Bonzo",
                    "Alright, maybe I'm just weak after all..",
                    "But my masters are a lot stronger..",
                    "Just you wait...");
            case FLOOR_2, MASTER_2 -> sendBossDialogue("Scarf",
                    "Whatever...",
                    "You'll never beat my teacher..",
                    "His technique.. is too advanced..");
            case FLOOR_3, MASTER_3 -> sendBossDialogue("The Professor",
                    "Impossible... my research...");
            case FLOOR_4, MASTER_4 -> sendBossDialogue("Thorn",
                    "This is it...where shall I go now?",
                    "All those memories will be lost in time, like tears in rain...",
                    "Congratulations humans, you may pass.");
            case FLOOR_5, MASTER_5 -> sendBossDialogue("Livid",
                    "Impossible! How did you figure out which one I was?!",
                    "If you think this is the end, you are so wrong!",
                    "My shadows are everywhere, THEY WILL FIND YOU!!");
            case FLOOR_6, MASTER_6 -> sendBossDialogue("Sadan",
                    "NOOOOOOOOO!!! THIS IS IMPOSSIBLE!!",
                    "FATHER, FORGIVE ME!!!");
            case FLOOR_7, MASTER_7 -> sendBossDialogue("Necron",
                    "How... could mere adventurers...",
                    "The Wither King... will not forget this...");
        }
    }

    private void spawnBossAdds(String name, int count, double healthMult, double damageMult) {
        if (bossSpawn == null) return;
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2 * i) / Math.max(1, count) + Math.PI / 4;
            Pos spot;
            if (arena != null && arenaEntered) {
                spot = arena.ringSpot(i, count, 5.5);
            } else {
                Pos base = bossSpawn.pos();
                spot = new Pos(base.x() + Math.cos(angle) * 5.5, base.y(), base.z() + Math.sin(angle) * 5.5);
            }
            EntityType type = i % 2 == 0 ? EntityType.ZOMBIE : EntityType.SKELETON;
            spawnBossMinion(type, name, spot, healthMult, damageMult, false, false, false, null);
        }
    }

    private void spawnEntranceWave() {
        if (bossSpawn == null) return;
        entranceWave++;
        // Hypixel: The Watcher summons 9 + floorTier undead in total (E=9, F1=10 ... F7=16).
        int total = 9 + DungeonBalance.index(floor);
        int base = total / 3;
        int rem = total % 3;
        int count = base + (entranceWave <= rem ? 1 : 0);
        entranceWaveAlive = 0;
        Pos basePos = encounterPos();
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2 * i) / Math.max(1, count);
            Pos raw = new Pos(basePos.x() + Math.cos(angle) * 5.0, basePos.y(), basePos.z() + Math.sin(angle) * 5.0);
            Pos spot = ensureSpawnPos(raw, i + 1);
            if (spot == null) spot = ensureSpawnPos(basePos, 0);
            if (spot == null) spot = basePos;
            EntityType type = i % 2 == 0 ? EntityType.ZOMBIE : EntityType.SKELETON;
            String undeadName = "Watcher Undead";
            DungeonMob undead = new DungeonMob(
                    type, undeadName,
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
        String[] spawnLines = watcherSpawnLines();
        sendBossLine("The Watcher", spawnLines[new Random().nextInt(spawnLines.length)]);
        if (entranceWave >= 3) {
            sendBossLine("The Watcher", "That will be enough for now.");
        }
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.sendMessage(text("<gray>The Watcher summons undead! <white>(Wave " + entranceWave + "/3)"));
            sendDungeonActionBar(p, 40, "<gray>Watcher Undead remaining: <red>" + entranceWaveAlive);
        }
    }

    private void handleEntranceUndeadKilled() {
        entranceWaveAlive = Math.max(0, entranceWaveAlive - 1);
        for (SkyblockPlayer p : members.values()) {
            if (p.isOnline() && entranceWaveAlive > 0) {
                sendDungeonActionBar(p, 40, "<gray>Watcher Undead remaining: <red>" + entranceWaveAlive);
            }
        }
        if (entranceWaveAlive > 0) return;
        if (entranceWave < 3) {
            spawnEntranceWave();
            return;
        }
        sendBossLine("The Watcher", "You have proven yourself. You may pass.");
        if (floor != DungeonFloor.ENTRANCE) {
            // F1+: the Blood Room portal lights up; the party must enter it to reach the arena.
            openBossPortal();
            return;
        }
        // Entrance: The Watcher is invulnerable and the run completes directly.
        announceBossDefeated("The Watcher");
        completeDungeon();
    }

    // ── Per-floor boss mechanics (arena phases) ───────────────────────────

    private void spawnScarfStudents() {
        if (destroyed || completed) return;
        boolean master = floor.isMasterMode();
        boolean stronger = bossPhase >= 1;
        String[] names = {"Undead Warrior", "Undead Archer", "Undead Mage", "Undead Priest"};
        EntityType[] types = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.ZOMBIE_VILLAGER, EntityType.ZOMBIE};
        double[] health = {0.85, 0.75, 0.75, 0.9};
        double[] damage = {0.65, 0.6, 0.65, 0.55};
        int count = master ? 8 : 4;
        double mult = stronger ? 1.15 : 1.0;
        for (int i = 0; i < count; i++) {
            int role = i % 4;
            spawnBossMinion(types[role], names[role], minionSpot(i, count, 10.0),
                    health[role] * mult, damage[role] * mult, false, true, true, null);
        }
    }

    /** Floor II / M2 phase 1 cleared: Scarf revives (still shielded) and revives stronger Undeads. */
    private void onScarfStudentsDefeated() {
        if (destroyed || completed || bossSpawn == null) return;
        clearBossMinions();
        DungeonMob old = bossMob;
        bossMob = null;
        if (old != null && !old.isRemoved()) {
            try { old.remove(); } catch (Exception ignored) {}
        }
        bossPhase = 1;
        String name = "Scarf";
        EntityType type = floor == DungeonFloor.MASTER_2 ? EntityType.ZOMBIE_VILLAGER : DungeonBalance.bossType(floor);
        DungeonMob revived = createBossMob(type, name, 1.0, 1.1, true, 0);
        placeBossMob(revived, bossSpawn.pos());
        sendBossDialogue("Scarf",
                "Those toys are not strong enough I see.",
                "Don't get too excited though.",
                "Did you forget? I was taught by the best! Let's dance.");
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showTitle(Title.title(
                    text("<dark_red><bold>SCARF REVIVES!"),
                    text("<gray>Defeat his revived Undeads to break his barrier!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 1f, 1.1f));
            if (bossBar != null) p.showBossBar(bossBar);
        }
        spawnScarfStudents();
        System.out.printf("[Dungeon] Scarf revived (phase 1, shield up) for %s (%s)%n", floor.shortName(), id);
    }

    /** Floor II / M2 phase 2: revived Undeads dead -> Scarf's barrier breaks. */
    private void onScarfUndeadDefeated() {
        if (destroyed || completed || bossSpawn == null) return;
        clearBossMinions();
        bossPhase = 2;
        if (bossMob == null || bossMob.isDead()) {
            DungeonMob fresh = createBossMob(DungeonBalance.bossType(floor), "Scarf", 1.0, 1.15, false, 0);
            placeBossMob(fresh, bossSpawn.pos());
        } else {
            bossMob.setShielded(false);
        }
        sendBossLine("Scarf", "Fine then! I'll take you myself!");
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showTitle(Title.title(
                    text("<dark_red><bold>SCARF"),
                    text("<gray>The barrier is gone - defeat Scarf!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 1f, 1.1f));
        }
        System.out.printf("[Dungeon] Scarf vulnerable (phase 2) for %s (%s)%n", floor.shortName(), id);
    }

    private static final String[] PROFESSOR_GUARDIAN_NAMES = {
            "Chaos Guardian", "Healthy Guardian", "Reinforced Guardian", "Laser Guardian"
    };
    private static final EntityType[] PROFESSOR_GUARDIAN_TYPES = {
            EntityType.SKELETON, EntityType.ZOMBIE, EntityType.WITHER_SKELETON, EntityType.ZOMBIE
    };

    private void spawnProfessorGuardians() {
        for (int i = 0; i < 4; i++) {
            spawnProfessorGuardian(i, 0.8, 0.7, minionSpot(i, 4, 10.5));
        }
    }

    private void spawnProfessorGuardian(int slot, double healthMult, double damageMult, Pos pos) {
        final int s = slot;
        final double hm = healthMult;
        final double dm = damageMult;
        spawnBossMinion(PROFESSOR_GUARDIAN_TYPES[s], PROFESSOR_GUARDIAN_NAMES[s], pos, hm, dm, false, true, true,
                () -> onGuardianKilled(s));
    }

    /**
     * Floor III / M3: a defeated Guardian is revived after 10s (7s in Master
     * Mode) with 80% health unless all four Guardians are dead at once.
     */
    private void onGuardianKilled(int slot) {
        if (destroyed || completed || bossPhase != 0 || bossSpawn == null) return;
        int aliveOthers = 0;
        for (DungeonMob m : bossMinions) {
            if (m != null && !m.isDead() && !m.isRemoved()) aliveOthers++;
        }
        if (aliveOthers == 0) return; // barrier will break; no revive
        if (!pendingGuardianRevives.add(slot)) return;
        int delay = floor.isMasterMode() ? 140 : 200;
        scheduleTask(() -> {
            pendingGuardianRevives.remove(slot);
            if (destroyed || completed || bossPhase != 0) return;
            if (bossMob == null || bossMob.isDead() || bossMob.isRemoved()) return;
            for (DungeonMob m : bossMinions) {
                if (m != null && !m.isDead() && !m.isRemoved()
                        && m.displayName().equals(PROFESSOR_GUARDIAN_NAMES[slot])) return;
            }
            spawnProfessorGuardian(slot, 0.8 * 0.8, 0.7, minionSpot(slot, 4, 10.5));
        }, delay);
    }

    /** Floor III / M3: all four Guardians dead -> The Professor's barrier breaks (phase 2). */
    private void onProfessorBarrierBroken() {
        if (destroyed || completed) return;
        bossPhase = 1;
        bossAbilityTimer = 0;
        pendingGuardianRevives.clear();
        clearBossMinions();
        if (bossMob != null) bossMob.setShielded(false);
        sendBossDialogue("The Professor",
                "Oh? You found my Guardians' one weakness?",
                "Even if you took my barrier down, I can still fight.",
                "This time I'll be your opponent!");
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showTitle(Title.title(
                    text("<dark_red><bold>THE PROFESSOR"),
                    text("<gray>The barrier is down - defeat The Professor!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 1f, 1.1f));
        }
    }

    /** Floor III / M3 phase 3: at 25% HP the Professor transforms and summons Rogue Guardians. */
    private void onProfessorPhase3() {
        if (destroyed || completed || bossPhase != 1) return;
        bossPhase = 2;
        bossAbilityTimer = 0;
        if (bossMob != null) bossMob.setShielded(false);
        sendBossDialogue("The Professor",
                "I see. You have forced me to use my ultimate technique.",
                "These Guardians aren't just for show I'm afraid!",
                "The process is irreversible, but I'll be stronger than a Wither now!");
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showTitle(Title.title(
                    text("<dark_red><bold>THE PROFESSOR"),
                    text("<gray>The Professor transforms!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 1f, 1.2f));
        }
        for (int i = 0; i < 2; i++) {
            spawnBossMinion(EntityType.ZOMBIE, "Rogue Guardian", minionSpot(i, 2, 7.0),
                    0.7, 0.8, false, true, false, null);
        }
        System.out.printf("[Dungeon] The Professor phase 3 (Rogue Guardians) for %s (%s)%n", floor.shortName(), id);
    }

    private void triggerProfessorStrike() {
        List<SkyblockPlayer> targets = onlineInInstance();
        if (targets.isEmpty()) return;
        SkyblockPlayer target = targets.get(new Random().nextInt(targets.size()));
        Pos strikePos = target.getPosition();
        double damage = DungeonBalance.mobDamage(floor, true) * 1.1;
        sendBossLine("The Professor", "How do you like the taste of Gunpowder?");
        // Giga Heal: restores 4% max health on each strike.
        try {
            if (bossMob != null && !bossMob.isDead()) {
                float max = bossMob.baseStat(Stats.HEALTH);
                if (bossMob.getHealth() < max) {
                    bossMob.setHealth(Math.min(max, bossMob.getHealth() + max * 0.04f));
                    sendBossLine("The Professor", "Another flawless Giga Heal. You are making this too easy for me!");
                }
            }
        } catch (Throwable ignored) {}
        for (SkyblockPlayer p : targets) {
            sendDungeonActionBar(p, 30, "<red>TNT Rain incoming! <gray>Move away!");
            p.playSound(Sound.sound(Key.key("entity.tnt.primed"), Sound.Source.PLAYER, 0.9f, 1f));
        }
        scheduleTask(() -> {
            if (destroyed || completed) return;
            if (bossMob == null || bossMob.isDead()) return;
            for (SkyblockPlayer p : onlineInInstance()) {
                Pos pp = p.getPosition();
                double dx = pp.x() - strikePos.x();
                double dz = pp.z() - strikePos.z();
                if (dx * dx + dz * dz <= 4.0 * 4.0 && Math.abs(pp.y() - strikePos.y()) <= 4) {
                    double len = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
                    p.setVelocity(new Vec((dx / len) * 0.7, 0.45, (dz / len) * 0.7));
                    p.playSound(Sound.sound(Key.key("entity.generic.explode"), Sound.Source.PLAYER, 0.9f, 1.1f));
                    p.removeHealth(damage);
                    fun.ascent.skyblock.player.combat.DamageIndicator.spawn(instance,
                            p.getPosition().add(0, 1, 0), damage, false);
                }
            }
        }, 30);
    }

    private static final String[] SPIRIT_ANIMAL_NAMES = {
            "Spirit Chicken", "Spirit Rabbit", "Spirit Sheep", "Spirit Wolf"
    };
    private static final EntityType[] SPIRIT_ANIMAL_TYPES = {
            EntityType.CHICKEN, EntityType.RABBIT, EntityType.SHEEP, EntityType.WOLF
    };

    private void spawnSpiritAnimals() {
        spiritAnimalKills = 0;
        spiritAnimalTarget = floor.isMasterMode() ? 30 : 25;
        bossPhase = 0;
        spawnSpiritAnimalWave();
    }

    private void spawnSpiritAnimalWave() {
        if (destroyed || completed || bossPhase != 0) return;
        int remaining = Math.max(0, spiritAnimalTarget - spiritAnimalKills);
        if (remaining <= 0) {
            spawnSpiritBear();
            return;
        }
        int count = Math.min(5, remaining);
        for (int i = 0; i < count; i++) {
            int idx = spiritAnimalKills + i;
            spawnBossMinion(SPIRIT_ANIMAL_TYPES[idx % 4], SPIRIT_ANIMAL_NAMES[idx % 4],
                    minionSpot(i, count, 10.5), 0.42, 0.5, false, true, true,
                    () -> spiritAnimalKills++);
        }
    }

    /** Floor IV / M4: a wave of Spirit animals was cleared; send the next wave until 25/30 kills. */
    private void onSpiritAnimalsWaveCleared() {
        if (destroyed || completed || bossPhase != 0) return;
        if (spiritAnimalKills < spiritAnimalTarget) {
            spawnSpiritAnimalWave();
        } else {
            spawnSpiritBear();
        }
    }

    private void spawnSpiritBear() {
        if (destroyed || completed) return;
        clearBossMinions();
        bossPhase = 1;
        sendBossLine("Thorn", "Go my Spirits, go! Unsullied souls!");
        sendBossLine("Thorn", "Behold! The Spirit Bear joins the show!");
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showTitle(Title.title(
                    text("<dark_red><bold>SPIRIT BEAR"),
                    text("<gray>Defeat the Spirit Bear to weaken Thorn!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.playSound(Sound.sound(Key.key("entity.polar_bear.growl"), Sound.Source.PLAYER, 1f, 1f));
        }
        spawnBossMinion(EntityType.POLAR_BEAR, "Spirit Bear", minionSpot(0, 1, 8.0),
                2.2, 0.9, false, true, true, null);
        System.out.printf("[Dungeon] Spirit Bear spawned for %s (%s) after %d spirit kills%n",
                floor.shortName(), id, spiritAnimalKills);
    }

    /** Floor IV / M4: Spirit Bear dead -> Thorn becomes vulnerable and sends Spirit Chickens. */
    private void onSpiritBearDefeated() {
        if (destroyed || completed) return;
        bossPhase = 2;
        bossAbilityTimer = 0;
        clearBossMinions();
        if (bossMob != null) bossMob.setShielded(false);
        sendBossLine("Thorn", "No! My Spirit Bear! Now you face me directly!");
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showTitle(Title.title(
                    text("<dark_red><bold>THORN"),
                    text("<gray>Thorn is now vulnerable!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 1f, 1.1f));
        }
        for (int i = 0; i < 2; i++) {
            spawnBossMinion(EntityType.CHICKEN, "Spirit Chicken", minionSpot(i, 2, 6.5), 0.4, 0.45, false, true, false, null);
        }
        System.out.printf("[Dungeon] Thorn vulnerable (phase 2) for %s (%s)%n", floor.shortName(), id);
    }

    private static final String[] LIVID_COLORS = {
            "<dark_red>", "<red>", "<gold>", "<yellow>", "<dark_green>",
            "<green>", "<dark_aqua>", "<dark_blue>", "<dark_purple>"
    };
    private String lividRealName = "Livid";

    private void spawnLividClones() {
        // The real Livid already uses one colour; clones use the other eight colours.
        String realColor = "<red>";
        if (lividRealName.contains(">")) realColor = lividRealName.substring(0, lividRealName.indexOf('>') + 1);
        int cloneIndex = 0;
        for (int i = 0; i < 9; i++) {
            String color = LIVID_COLORS[i];
            if (color.equals(realColor)) continue;
            Pos pos = resolveMinionSpot(minionSpot(cloneIndex + 1, 9, 10.5), cloneIndex + 1);
            String cloneName = color + "Livid";
            DungeonMob clone = new DungeonMob(
                    EntityType.ZOMBIE, cloneName,
                    DungeonBalance.mobLevel(floor, true),
                    DungeonBalance.mobHealth(floor, true),
                    DungeonBalance.mobDamage(floor, true),
                    DungeonBalance.mobSpeed(floor),
                    DungeonBalance.mobXp(floor, false) * 0.35,
                    DungeonBalance.mobCoins(floor, false),
                    2,
                    entityTypeToCategory(EntityType.ZOMBIE),
                    false,
                    this::handleLividCloneKilled
            );
            clone.setInstance(instance, pos);
            spawnedMobs.add(clone);
            bossMinions.add(clone);
            cloneIndex++;
        }
    }

    /**
     * Floor V / M5: killing a clone enrages the real Livid — he heals to full
     * and nearby clones recover 25% max HP; only killing the real one wins.
     */
    private void handleLividCloneKilled() {
        if (destroyed || completed) return;
        bossMinions.removeIf(m -> m == null || m.isDead() || m.isRemoved());
        DungeonMob real = bossMob;
        if (real == null || real.isDead() || real.isRemoved()) return;
        try {
            real.setHealth(real.baseStat(Stats.HEALTH));
            for (DungeonMob m : bossMinions) {
                if (m == null || m.isDead() || m.isRemoved() || m == real) continue;
                float max = m.baseStat(Stats.HEALTH);
                m.setHealth(Math.min(max, m.getHealth() + max * 0.25f));
            }
        } catch (Throwable ignored) {}
        String[] lines = {
                "I am Livid, but I am not Livid.",
                "I am but a shadow.",
                "Keep looking!",
                "Wrong one!",
                "You look like a real fool right now."
        };
        sendBossLine("Livid", lines[new Random().nextInt(lines.length)]);
    }

    // ── Floor VI / M6 Sadan: Terracotta -> Giants -> Sadan ────────────────

    private static final String[] SADAN_GIANT_NAMES = {
            "The Diamond Giant", "L.A.S.R.", "Bigfoot", "Jolly Pink Giant"
    };

    private void spawnTerracottaGiants() {
        bossPhase = 0;
        pendingTerracottaRevives.clear();
        int count = floor.isMasterMode() ? 8 : 4;
        for (int i = 0; i < count; i++) {
            spawnTerracotta(i, count);
        }
    }

    private void spawnTerracotta(int slot, int count) {
        final int s = slot;
        final int c = count;
        spawnBossMinion(EntityType.ZOMBIE, "Terracotta", minionSpot(s, c, 10.5),
                0.8, 0.65, false, true, true, () -> onTerracottaKilled(s, c));
    }

    /** Terracotta revive after 10s unless the whole group is dead at once. */
    private void onTerracottaKilled(int slot, int count) {
        if (destroyed || completed || bossPhase != 0) return;
        int aliveOthers = 0;
        for (DungeonMob m : bossMinions) {
            if (m != null && !m.isDead() && !m.isRemoved()) aliveOthers++;
        }
        if (aliveOthers == 0) return;
        if (!pendingTerracottaRevives.add(slot)) return;
        scheduleTask(() -> {
            pendingTerracottaRevives.remove(slot);
            if (destroyed || completed || bossPhase != 0) return;
            if (bossMob == null || bossMob.isDead() || bossMob.isRemoved()) return;
            int alive = 0;
            for (DungeonMob m : bossMinions) {
                if (m != null && !m.isDead() && !m.isRemoved()) alive++;
            }
            if (alive >= count) return;
            spawnTerracotta(slot, count);
        }, 200);
    }

    /** Floor VI / M6 phase 1 cleared: Sadan unleashes his four Giants (phase 2). */
    private void onTerracottaPhaseCleared() {
        if (destroyed || completed) return;
        bossPhase = 1;
        bossAbilityTimer = 0;
        pendingTerracottaRevives.clear();
        clearBossMinions();
        boolean master = floor.isMasterMode();
        sendBossDialogue("Sadan", "ENOUGH!", "My giants! Unleashed!");
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showTitle(Title.title(
                    text("<dark_red><bold>SADAN"),
                    text("<gray>The Giants awaken!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 1f, 1.05f));
        }
        for (int i = 0; i < 4; i++) {
            String name = master ? "Mutant Giant" : SADAN_GIANT_NAMES[i];
            spawnBossMinion(EntityType.IRON_GOLEM, name, minionSpot(i, 4, 11.0),
                    1.4, 0.95, false, true, true, null);
        }
        System.out.printf("[Dungeon] Sadan phase 2 (4 Giants) for %s (%s)%n", floor.shortName(), id);
    }

    /** Floor VI / M6 phase 2 cleared: Sadan unshields for the Giant Sword phase (phase 3). */
    private void onSadanGiantsDefeated() {
        if (destroyed || completed) return;
        bossPhase = 2;
        bossAbilityTimer = 0;
        clearBossMinions();
        if (bossMob != null) bossMob.setShielded(false);
        sendBossDialogue("Sadan",
                "You've managed to kill a Giant! Good luck with the rest of them!",
                "ENOUGH! I'll crush you myself!");
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showTitle(Title.title(
                    text("<dark_red><bold>SADAN"),
                    text("<gray>Sadan is now vulnerable!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 1f, 1.1f));
        }
    }

    /** Floor VII / M7: sequential Wither Lords (Maxor -> Storm -> Goldor -> Necron). */
    private void applyWitherLordArenaColor(int phase) {
        Block color = switch (Math.floorMod(phase, 4)) {
            case 0 -> Block.PURPLE_CONCRETE;
            case 1 -> Block.LIGHT_BLUE_TERRACOTTA;
            case 2 -> Block.GOLD_BLOCK;
            default -> Block.RED_TERRACOTTA;
        };
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (Math.abs(dx) + Math.abs(dz) == 4) {
                    instance.setBlock(BossArena.CENTER_X + dx, BossArena.FLOOR_Y, BossArena.CENTER_Z + dz, color);
                }
            }
        }
    }

    private void spawnWitherLord(int phase) {
        if (destroyed || completed || bossSpawn == null) return;
        bossPhase = phase;
        bossAbilityTimer = 0;
        applyWitherLordArenaColor(phase);
        String name = DungeonBalance.bossPhaseName(floor, phase);
        EntityType type = DungeonBalance.bossType(floor);
        double damageMult = phase == 3 ? 1.15 : 1.0;
        DungeonMob lord = createBossMob(type, name, 0.85, damageMult, false, 0);
        placeBossMob(lord, bossSpawn.pos());

        hideBossBar();
        String masterPrefix = floor.isMasterMode() ? "<dark_purple>Master Mode <dark_gray>| " : "";
        bossBar = BossBar.bossBar(
                text(masterPrefix + "<red><bold>" + name + " <gray>- <white>0%"),
                1f, BossBar.Color.RED, BossBar.Overlay.PROGRESS);
        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            p.showBossBar(bossBar);
            p.showTitle(Title.title(
                    text("<dark_red><bold>" + name.toUpperCase()),
                    text("<red>" + name + " <gray>has appeared!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
            p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 0.8f, 1f));
        }
        switch (phase) {
            case 0 -> sendBossDialogue("Maxor", "You dare enter the domain of the Wither Lords?");
            case 1 -> sendBossDialogue("Storm", "Feel the fury of the storm!");
            case 2 -> sendBossDialogue("Goldor", "None shall pass through my fortress!");
            default -> sendBossDialogue("Necron", "You have done well to reach me. Now face the wrath of Necron!");
        }
        System.out.printf("[Dungeon] Spawned Wither Lord %s (phase %d) for %s (%s)%n",
                name, phase, floor.shortName(), id);
    }

    private void handleBossKilled() {
        if (completed || destroyed) return;
        // Floor I: Bonzo revives once into his Undead Finale phase.
        if (isBonzoFloor() && !bonzoRevived) {
            bonzoRevived = true;
            bossPhase = 1;
            bossAbilityTimer = 0;
            bossMob = null;
            sendBossDialogue("Bonzo", "Oh I'm dead!", "Sike!");
            for (SkyblockPlayer p : members.values()) {
                if (!p.isOnline()) continue;
                p.showTitle(Title.title(
                        text("<dark_red><bold>UNDEAD FINALE"),
                        text("<red>Bonzo <gray>has revived!"),
                        Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
                p.sendMessage(text("<red>Bonzo <gray>revives! <dark_red>Stronger balloon barrages incoming!"));
                p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 1f, 1.3f));
            }
            scheduleTask(this::spawnBonzoRevived, 20);
            return;
        }
        // Floor II: Scarf's shielded phases transition instead of completing.
        if (isScarfFloor() && bossPhase == 0) {
            onScarfStudentsDefeated();
            return;
        }
        if (isScarfFloor() && bossPhase == 1) {
            onScarfUndeadDefeated();
            return;
        }
        // Floor VII: chain Maxor -> Storm -> Goldor -> Necron.
        if (isWitherLordsFloor() && bossPhase < DungeonBalance.bossPhaseCount(floor) - 1) {
            String defeated = DungeonBalance.bossPhaseName(floor, bossPhase);
            int next = bossPhase + 1;
            String nextName = DungeonBalance.bossPhaseName(floor, next);
            clearBossMinions();
            hideBossBar();
            bossMob = null;
            announceBossDefeated(defeated);
            for (SkyblockPlayer p : members.values()) {
                if (!p.isOnline()) continue;
                p.sendMessage(text("<dark_red>[BOSS] <red>" + nextName + "<gray> approaches..."));
                p.playSound(Sound.sound(Key.key("entity.wither.spawn"), Sound.Source.PLAYER, 0.8f, 1.1f));
            }
            scheduleTask(() -> {
                if (!destroyed && !completed) spawnWitherLord(next);
            }, 30);
            return;
        }
        announceBossDefeated(DungeonBalance.bossPhaseName(floor, bossPhase));
        sendBossWinDialogue();
        hideBossBar();
        clearBossMinions();
        bossMob = null;
        completeDungeon();
    }

    private void spawnBonzoRevived() {
        if (destroyed || completed || bossSpawn == null) return;
        String bossName = "Bonzo";
        DungeonMob boss = createBossMob(DungeonBalance.bossType(floor), bossName, 0.75, 1.25, false, 8);
        placeBossMob(boss, bossSpawn.pos());
        spawnBossAdds("Undead Performer", 2, 0.5, 0.8);
        sendBossDialogue("Bonzo",
                "Hoho, looks like you killed me!",
                "You fools!",
                "Check mate.",
                "I can revive myself and become much stronger!");
        for (SkyblockPlayer p : members.values()) {
            if (p.isOnline() && bossBar != null) p.showBossBar(bossBar);
        }
    }

    private void clearTempHazardBlocks() {
        for (BlockVec vec : new ArrayList<>(tempHazardBlocks)) {
            try {
                instance.setBlock(vec, Block.AIR);
            } catch (Exception ignored) {}
        }
        tempHazardBlocks.clear();
    }

    private static String formatTime(long elapsedSeconds) {
        if (elapsedSeconds < 60) return elapsedSeconds + "s";
        long minutes = elapsedSeconds / 60;
        long seconds = elapsedSeconds % 60;
        return minutes + "m " + seconds + "s";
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
        if (portalParticleTask != null) {
            portalParticleTask.cancel();
            portalParticleTask = null;
        }
        for (Task task : new ArrayList<>(scheduledTasks)) {
            try { task.cancel(); } catch (Exception ignored) {}
        }
        scheduledTasks.clear();
        bossPortalOpen = false;
        clearPortalBlocks();
        clearTempHazardBlocks();
        clearBossMinions();
        pendingGuardianRevives.clear();
        pendingTerracottaRevives.clear();
        hideBossBar();

        long elapsedSeconds = startedAt > 0 ? Math.max(1, (System.currentTimeMillis() - startedAt) / 1000) : 0;
        double xp = DungeonBalance.completionXp(floor);
        double coins = DungeonBalance.completionCoins(floor);
        String floorName = DungeonFloors.displayName(floor.shortName());
        String timeText = formatTime(elapsedSeconds);
        String bossName = DungeonBalance.bossOverviewName(floor);

        for (SkyblockPlayer p : members.values()) {
            if (!p.isOnline()) continue;
            SkillRegistry.grantXp(p, SkillType.DUNGEONEERING, xp);
            p.addCoins(coins);
            p.showTitle(Title.title(
                    text("<green><bold>DUNGEON CLEARED!"),
                    text("<gray>" + floorName + " <dark_gray>- <white>" + timeText),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(500))));
            p.playSound(Sound.sound(Key.key("ui.toast.challenge_complete"), Sound.Source.PLAYER, 1f, 1f));
            p.sendMessage(text("<dark_gray>------------------------------------------------"));
            p.sendMessage(text(" <green><bold>DUNGEON CLEARED!"));
            p.sendMessage(text(" <gray>Floor: <white>" + floorName));
            p.sendMessage(text(" <gray>Boss: <red>" + bossName));
            p.sendMessage(text(" <gray>Time: <yellow>" + timeText));
            p.sendMessage(text(" <gray>Rewards: <aqua>+" + (int) xp + " Dungeoneering XP<gray>, <gold>+"
                    + (int) coins + " Coins"));
            p.sendMessage(text("<dark_gray>------------------------------------------------"));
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
        if ("ARTHROPOD".equals(category)) return MobCategory.ARTHROPOD;
        if ("ANIMAL".equals(category)) return MobCategory.ANIMAL;
        if ("CONSTRUCT".equals(category)) return MobCategory.CONSTRUCT;
        return MobCategory.UNDEAD;
    }

    private static MobCategory entityTypeToCategory(EntityType type) {
        if (type == EntityType.SKELETON || type == EntityType.STRAY) return MobCategory.SKELETAL;
        if (type == EntityType.WITHER_SKELETON) return MobCategory.WITHER;
        if (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER) return MobCategory.ARTHROPOD;
        if (type == EntityType.IRON_GOLEM) return MobCategory.CONSTRUCT;
        if (type == EntityType.CHICKEN || type == EntityType.RABBIT || type == EntityType.SHEEP || type == EntityType.WOLF) {
            return MobCategory.ANIMAL;
        }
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
        if (portalParticleTask != null) {
            portalParticleTask.cancel();
            portalParticleTask = null;
        }
        for (Task task : new ArrayList<>(scheduledTasks)) {
            try { task.cancel(); } catch (Exception ignored) {}
        }
        scheduledTasks.clear();
        if (mortNpcId != null) {
            try {
                SkyblockNPCManager.removeNPCbyID(mortNpcId);
            } catch (Exception ignored) {}
            mortNpcId = null;
        }
        hideBossBar();
        bossPortalOpen = false;
        clearTempHazardBlocks();
        // Remove every spawned mob/entity from the instance so the pooled world
        // is clean and no dead entities linger.
        for (DungeonMob mob : new ArrayList<>(spawnedMobs)) {
            if (mob == null) continue;
            try {
                if (!mob.isRemoved()) mob.remove();
            } catch (Exception ignored) {}
        }
        spawnedMobs.clear();
        bossMinions.clear();
        pendingGuardianRevives.clear();
        pendingTerracottaRevives.clear();
        bossMob = null;
        clearPortalBlocks();
        portalCenter = null;
        pendingSpawns.clear();
        members.clear();
    }

    private record PendingSpawn(Pos pos, RoomType roomType, DungeonBalance.MobTemplate template, Room room) {}

    private static final class DungeonDoor {
        final DoorType type;
        final Room roomA;
        final Room roomB;
        final int centerX;
        final int centerZ;
        final List<int[]> blocks = new ArrayList<>();
        boolean open;

        DungeonDoor(DoorType type, Room roomA, Room roomB, int centerX, int centerZ) {
            this.type = type;
            this.roomA = roomA;
            this.roomB = roomB;
            this.centerX = centerX;
            this.centerZ = centerZ;
        }
    }

    private static final class RoomProgress {
        final Object key;
        final List<Room> cells = new ArrayList<>();
        boolean activated;
        boolean cleared;
        boolean keyAwarded;
        int alive;
        int total;

        RoomProgress(Object key) {
            this.key = key;
        }
    }

    public UUID id() { return id; }
    public DungeonFloor floor() { return floor; }
    public DungeonGenerator generator() { return generator; }
    public InstanceContainer instance() { return instance; }
    public Map<Room, String> roomNameMap() { return roomNameMap; }

    private enum DoorType {
        NORMAL, STARTER, BLOOD, WITHER
    }
}
