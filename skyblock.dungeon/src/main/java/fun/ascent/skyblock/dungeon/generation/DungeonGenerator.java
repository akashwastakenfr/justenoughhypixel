package fun.ascent.skyblock.dungeon.generation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class DungeonGenerator {

    private static final int MIN_PATH_LENGTH = 3;
    private static final int MAX_PATH_LENGTH = 14;
    private static final int MAX_SHAPE_ATTEMPTS = 100;
    private static final int MAX_CONNECT_TRIES = 100;
    private static final int MAX_GENERATION_ATTEMPTS = 1000;

    private final DungeonConfig config;
    private final int width;
    private final int height;
    private final Room[][] grid;
    private final LinkedHashMap<Room, RoomShapeHandler> shapeHandlers = new LinkedHashMap<>();
    private final Map<RoomType, Integer> specialRequirements;

    private List<Room> mainPath = new ArrayList<>();
    private Random random;

    public DungeonGenerator(DungeonConfig config) {
        this.config = config;
        this.width = config.width();
        this.height = config.height();
        this.grid = new Room[width][height];
        this.specialRequirements = config.specialRoomRequirements();
    }

    public void generate(long seed) {
        long start = System.nanoTime();
        RuntimeException lastFailure = null;
        boolean generated = false;

        for (int attempt = 0; attempt < MAX_GENERATION_ATTEMPTS; attempt++) {
            long attemptSeed = seed + attempt;
            random = new Random(attemptSeed);
            mainPath = new ArrayList<>();
            shapeHandlers.clear();

            try {
                initializeGrid();
                placeStartAndEnd();
                generateMainPath();
                placeFairyRoom();
                generateAndPlaceShapes();
                cleanInternalConnections();
                connectAllRooms();
                placeSpecialRooms();
                if (!validateLayout()) {
                    throw new IllegalStateException("Generated layout failed validation");
                }
                generated = true;
                lastFailure = null;
                break;
            } catch (RuntimeException e) {
                lastFailure = e;
            }
        }

        if (!generated) {
            throw new IllegalStateException("Failed to generate dungeon after " + MAX_GENERATION_ATTEMPTS + " attempts", lastFailure);
        }

        long elapsed = System.nanoTime() - start;
        System.out.printf("[Dungeon] Generated %dx%d layout in %.2fms%n", width, height, elapsed / 1_000_000.0);
    }

    private void initializeGrid() {
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                grid[x][y] = new Room(new GridPoint(x, y), RoomType.NORMAL);
            }
        }
    }

    private void placeStartAndEnd() {
        GridPoint startPos = randomWallPosition();
        GridPoint endPos;
        do {
            endPos = randomWallPosition();
        } while (sameWallOrRowCol(startPos, endPos) || startPos.distance(endPos) < 2);

        roomAt(startPos).setType(RoomType.SPAWN);
        roomAt(endPos).setType(RoomType.BLOOD);
    }

    private GridPoint randomWallPosition() {
        return switch (random.nextInt(4)) {
            case 0 -> new GridPoint(random.nextInt(width), 0);
            case 1 -> new GridPoint(random.nextInt(width), height - 1);
            case 2 -> new GridPoint(0, random.nextInt(height));
            default -> new GridPoint(width - 1, random.nextInt(height));
        };
    }

    private boolean sameWallOrRowCol(GridPoint a, GridPoint b) {
        return a.x() == b.x() || a.y() == b.y();
    }

    private void generateMainPath() {
        Room start = findRoom(RoomType.SPAWN);
        Room end = findRoom(RoomType.BLOOD);
        List<Room> path = PathFinder.findPath(random, grid, start, end, MIN_PATH_LENGTH, MAX_PATH_LENGTH);
        if (path.isEmpty()) {
            throw new RuntimeException("Failed to find main path");
        }

        for (int i = 0; i < path.size() - 1; i++) {
            Room current = path.get(i);
            Room next = path.get(i + 1);
            connectRooms(current, next);
        }
        mainPath = path;
    }

    private void placeFairyRoom() {
        List<Room> candidates = new ArrayList<>();
        for (int i = 3; i < mainPath.size() - 3; i++) {
            candidates.add(mainPath.get(i));
        }
        if (candidates.isEmpty()) {
            throw new RuntimeException("No candidates found for fairy room");
        }

        Room fairy = candidates.get(random.nextInt(candidates.size()));
        fairy.setType(RoomType.FAIRY);
    }

    private void generateAndPlaceShapes() {
        RoomShape[] possibleShapes = RoomShape.fittingShapes(width, height);
        possibleShapes = Arrays.stream(possibleShapes)
                .filter(shape -> !shape.excludeFromPlacement())
                .toArray(RoomShape[]::new);
        if (possibleShapes.length == 0) {
            throw new RuntimeException("No shapes fit dungeon grid");
        }

        int specialRoomCount = specialRequirements.values().stream()
                .mapToInt(Integer::intValue)
                .sum();

        for (int i = 0; i < MAX_SHAPE_ATTEMPTS; i++) {
            Set<Room> occupiedRooms = shapeHandlers.keySet();
            Set<Room> singleRooms = new HashSet<>();
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    Room room = grid[x][y];
                    if (room.type() == RoomType.NORMAL && !occupiedRooms.contains(room)) {
                        singleRooms.add(room);
                    }
                }
            }

            if (singleRooms.size() <= specialRoomCount) {
                break;
            }

            RoomShape shape = possibleShapes[random.nextInt(possibleShapes.length)];
            int rot = random.nextInt(4);
            placeShape(shape, rot);
        }

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                Room room = grid[x][y];
                if (room.type() == RoomType.NORMAL && !shapeHandlers.containsKey(room)) {
                    RoomShapeHandler handler = new RoomShapeHandler(RoomShape.SINGLE, 0);
                    handler.addRoom(room);
                    room.setShape(RoomShape.SINGLE);
                    shapeHandlers.put(room, handler);
                }
            }
        }
    }

    private void placeShape(RoomShape shape, int rot) {
        int x = random.nextInt(width);
        int y = random.nextInt(height);
        GridPoint coords = new GridPoint(x, y);
        if (canPlaceShape(shape, coords, rot)) {
            placeShapeAt(shape, coords, rot);
        }
    }

    private boolean canPlaceShape(RoomShape shape, GridPoint coords, int rot) {
        List<Room> rooms = new ArrayList<>();
        for (GridPoint point : shape.rotated(rot)) {
            int dx = coords.x() + point.x();
            int dy = coords.y() + point.y();
            if (dx < 0 || dx >= width || dy < 0 || dy >= height) {
                return false;
            }
            Room room = grid[dx][dy];
            if (room.type() != RoomType.NORMAL) {
                return false;
            }
            if (shapeHandlers.containsKey(room)) {
                return false;
            }
            rooms.add(room);
        }

        int inOutConnections = 0;
        for (Room room : rooms) {
            for (Room connected : room.connections()) {
                if (!rooms.contains(connected)) {
                    inOutConnections++;
                }
            }
        }
        return inOutConnections <= 2;
    }

    private void placeShapeAt(RoomShape shape, GridPoint coords, int rot) {
        RoomShapeHandler handler = new RoomShapeHandler(shape, rot);
        for (GridPoint point : shape.rotated(rot)) {
            Room room = grid[coords.x() + point.x()][coords.y() + point.y()];
            room.setShape(shape);
            handler.addRoom(room);
        }
        for (Room room : handler.rooms()) {
            shapeHandlers.put(room, handler);
        }
    }

    private void cleanInternalConnections() {
        Set<RoomShapeHandler> handlers = Collections.newSetFromMap(new IdentityHashMap<>());
        handlers.addAll(shapeHandlers.values());
        for (RoomShapeHandler handler : handlers) {
            List<Room> rooms = handler.rooms();
            for (Room room : rooms) {
                room.connections().removeIf(connected -> {
                    if (rooms.contains(connected)) {
                        connected.disconnect(room);
                        return true;
                    }
                    return false;
                });
            }
        }
    }

    private void connectAllRooms() {
        List<Room> stems = new ArrayList<>(mainPath);
        if (stems.size() >= 2) {
            stems.removeFirst();
            stems.removeLast();
        }
        if (stems.isEmpty()) {
            stems.addAll(mainPath);
        }

        Set<Room> visited = new HashSet<>();
        for (Room room : mainPath) {
            RoomShapeHandler handler = shapeHandlers.get(room);
            if (handler != null) {
                visited.addAll(handler.rooms());
            }
        }

        int mainPathIndex = 0;
        while (isThereUnconnectedRooms()) {
            Room currentRoom = stems.get(mainPathIndex % stems.size());
            if (!visited.contains(currentRoom) || mainPath.contains(currentRoom)) {
                RoomShapeHandler shapeHandler = shapeHandlers.get(currentRoom);
                if (shapeHandler != null) {
                    addShapeConnections(shapeHandler, stems, visited);
                } else {
                    addRoomConnections(currentRoom, stems, visited);
                }
                visited.add(currentRoom);
            }

            mainPathIndex++;
            if (mainPathIndex > MAX_CONNECT_TRIES) {
                break;
            }
        }

        if (isThereUnconnectedRooms() || !isLayoutConnected()) {
            connectRemainingNodes();
        }
    }

    private boolean isThereUnconnectedRooms() {
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                Room room = grid[x][y];
                RoomShapeHandler handler = shapeHandlers.get(room);
                if (handler != null) {
                    if (handler.rooms().stream().allMatch(r -> r.connections().isEmpty())) {
                        return true;
                    }
                } else if (room.connections().isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private void addShapeConnections(RoomShapeHandler shapeHandler, List<Room> stems, Set<Room> visited) {
        for (Room room : shapeHandler.rooms()) {
            addAdjacentRooms(room, stems, visited, shapeHandler);
        }
    }

    private void addRoomConnections(Room room, List<Room> stems, Set<Room> visited) {
        if (!visited.contains(room) && !mainPath.contains(room)) {
            visited.add(room);
            addAdjacentRooms(room, stems, visited, null);
        }
    }

    private void addAdjacentRooms(Room room, List<Room> stems, Set<Room> visited, RoomShapeHandler shapeHandler) {
        int x = room.position().x();
        int y = room.position().y();
        if (x > 0) {
            addNeighbor(room, stems, visited, shapeHandler, grid[x - 1][y]);
        }
        if (x < width - 1) {
            addNeighbor(room, stems, visited, shapeHandler, grid[x + 1][y]);
        }
        if (y > 0) {
            addNeighbor(room, stems, visited, shapeHandler, grid[x][y - 1]);
        }
        if (y < height - 1) {
            addNeighbor(room, stems, visited, shapeHandler, grid[x][y + 1]);
        }
    }

    private void addNeighbor(Room room, List<Room> stems, Set<Room> visited, RoomShapeHandler shapeHandler, Room neighbor) {
        RoomShapeHandler neighborShapeHandler = shapeHandlers.get(neighbor);
        boolean isMainPath = mainPath.contains(neighbor)
                || (neighborShapeHandler != null && neighborShapeHandler.rooms().stream().anyMatch(mainPath::contains));
        boolean isVisited = visited.contains(neighbor)
                || (neighborShapeHandler != null && neighborShapeHandler.rooms().stream().anyMatch(visited::contains));
        boolean isStem = stems.contains(neighbor)
                || (neighborShapeHandler != null && neighborShapeHandler.rooms().stream().anyMatch(stems::contains));
        boolean isShape = shapeHandler != null && shapeHandler.rooms().contains(neighbor);
        if (!isVisited && !isStem && !isMainPath && (shapeHandler == null || !isShape)) {
            connectRooms(room, neighbor);
            stems.add(neighbor);
        }
    }

    private void connectRemainingNodes() {
        Map<Room, Object> keyOf = new HashMap<>();
        Map<Object, List<Room>> nodes = new LinkedHashMap<>();
        collectNodes(keyOf, nodes);

        Room spawn = findRoom(RoomType.SPAWN);
        if (spawn == null) {
            throw new IllegalStateException("No spawn room");
        }
        Object spawnKey = keyOf.get(spawn);
        Set<Object> reachable = new LinkedHashSet<>();
        Deque<Object> queue = new ArrayDeque<>();
        reachable.add(spawnKey);
        queue.add(spawnKey);
        expandReachable(keyOf, nodes, reachable, queue);

        int guard = 0;
        while (reachable.size() < nodes.size()) {
            if (++guard > width * height + 16) {
                throw new IllegalStateException("Unable to connect all dungeon rooms");
            }
            boolean attached = false;
            outer:
            for (Object key : new ArrayList<>(reachable)) {
                for (Room room : nodes.get(key)) {
                    for (Room neighbor : adjacentRooms(room)) {
                        Object neighborKey = keyOf.get(neighbor);
                        if (neighborKey != null && !reachable.contains(neighborKey)) {
                            connectRooms(room, neighbor);
                            reachable.add(neighborKey);
                            queue.add(neighborKey);
                            expandReachable(keyOf, nodes, reachable, queue);
                            attached = true;
                            break outer;
                        }
                    }
                }
            }
            if (!attached) {
                throw new IllegalStateException("Disconnected dungeon grid region");
            }
        }
    }

    private void collectNodes(Map<Room, Object> keyOf, Map<Object, List<Room>> nodes) {
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                Room room = grid[x][y];
                RoomShapeHandler handler = shapeHandlers.get(room);
                Object key = handler != null ? handler : room;
                keyOf.put(room, key);
                nodes.computeIfAbsent(key, k -> new ArrayList<>()).add(room);
            }
        }
    }

    private void expandReachable(Map<Room, Object> keyOf, Map<Object, List<Room>> nodes,
                                 Set<Object> reachable, Deque<Object> queue) {
        while (!queue.isEmpty()) {
            Object key = queue.poll();
            for (Room room : nodes.get(key)) {
                for (Room connected : room.connections()) {
                    Object connectedKey = keyOf.get(connected);
                    if (connectedKey != null && reachable.add(connectedKey)) {
                        queue.add(connectedKey);
                    }
                }
            }
        }
    }

    private List<Room> adjacentRooms(Room room) {
        List<Room> result = new ArrayList<>(4);
        int x = room.position().x();
        int y = room.position().y();
        if (x > 0) result.add(grid[x - 1][y]);
        if (x < width - 1) result.add(grid[x + 1][y]);
        if (y > 0) result.add(grid[x][y - 1]);
        if (y < height - 1) result.add(grid[x][y + 1]);
        return result;
    }

    private boolean isLayoutConnected() {
        if (mainPath == null || mainPath.isEmpty()) {
            return false;
        }
        Room spawn = findRoom(RoomType.SPAWN);
        Room blood = findRoom(RoomType.BLOOD);
        if (spawn == null || blood == null) {
            return false;
        }

        Map<Room, Object> keyOf = new HashMap<>();
        Map<Object, List<Room>> nodes = new LinkedHashMap<>();
        collectNodes(keyOf, nodes);

        Set<Object> reachable = new LinkedHashSet<>();
        Deque<Object> queue = new ArrayDeque<>();
        Object spawnKey = keyOf.get(spawn);
        reachable.add(spawnKey);
        queue.add(spawnKey);
        expandReachable(keyOf, nodes, reachable, queue);

        return reachable.size() == nodes.size() && reachable.contains(keyOf.get(blood));
    }

    // --- Special Rooms ---

    private void placeSpecialRooms() {
        List<Room> singleRooms = new ArrayList<>();
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                Room room = grid[x][y];
                RoomShapeHandler handler = shapeHandlers.get(room);
                if (handler == null || handler.shape() != RoomShape.SINGLE) {
                    continue;
                }
                if (room.type() != RoomType.NORMAL) {
                    continue;
                }
                if (room.connections().size() > 1) {
                    continue;
                }
                singleRooms.add(room);
            }
        }

        int requiredRooms = specialRequirements.values().stream()
                .mapToInt(Integer::intValue)
                .sum();
        if (singleRooms.size() < requiredRooms) {
            List<Room> newlyCreated = makeSingleRoom(requiredRooms - singleRooms.size());
            singleRooms.addAll(newlyCreated);
        }
        if (singleRooms.size() < requiredRooms) {
            throw new RuntimeException("Not enough single rooms to place special rooms: required="
                    + requiredRooms + ", available=" + singleRooms.size());
        }

        Collections.shuffle(singleRooms, random);
        int index = 0;
        for (Map.Entry<RoomType, Integer> entry : specialRequirements.entrySet()) {
            int amount = entry.getValue();
            for (int i = 0; i < amount; i++) {
                Room room = singleRooms.get(index++);
                room.setType(entry.getKey());
            }
        }
    }

    private List<Room> makeSingleRoom(int requiredAmount) {
        List<Room> newlyCreatedRooms = new ArrayList<>();

        List<RoomShapeHandler> validShapes = new ArrayList<>();
        Set<RoomShapeHandler> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (RoomShapeHandler shapeHandler : shapeHandlers.values()) {
            if (shapeHandler.shape() == RoomShape.SINGLE) {
                continue;
            }
            if (seen.add(shapeHandler) && isActiveHandler(shapeHandler)) {
                validShapes.add(shapeHandler);
            }
        }
        Collections.shuffle(validShapes, random);

        int remaining = requiredAmount;
        Set<Room> processedRooms = new HashSet<>();
        for (RoomShapeHandler shapeHandler : validShapes) {
            if (remaining <= 0) {
                break;
            }
            if (!isActiveHandler(shapeHandler)) {
                continue;
            }

            List<Room> possibleRooms = new ArrayList<>();
            for (Room room : shapeHandler.rooms()) {
                if (room.connections().isEmpty() && !processedRooms.contains(room)) {
                    possibleRooms.add(room);
                }
            }
            if (possibleRooms.isEmpty()) {
                continue;
            }

            Room edge = null;
            if (shapeHandler.shape() == RoomShape.SQUARE || shapeHandler.shape() == RoomShape.L_SHAPE) {
                if (shapeHandler.shape() == RoomShape.SQUARE) {
                    edge = possibleRooms.get(random.nextInt(possibleRooms.size()));
                } else {
                    int subTries = 0;
                    do {
                        Room possibleEdge = possibleRooms.get(subTries);
                        List<Room> others = new ArrayList<>(shapeHandler.rooms());
                        others.remove(possibleEdge);
                        if (others.size() >= 2) {
                            Room other1 = others.get(0);
                            Room other2 = others.get(1);
                            if (other1.position().x() == other2.position().x()
                                    || other1.position().y() == other2.position().y()) {
                                edge = possibleEdge;
                                break;
                            }
                        }
                        subTries++;
                    } while (subTries < possibleRooms.size());

                    if (edge == null) {
                        edge = possibleRooms.get(random.nextInt(possibleRooms.size()));
                    }
                }
            } else {
                for (Room possible : possibleRooms) {
                    GridPoint coords = possible.position();
                    int x = coords.x();
                    int y = coords.y();
                    int nonSameNeighbors = 0;
                    if (x > 0 && !shapeHandler.rooms().contains(grid[x - 1][y])) nonSameNeighbors++;
                    if (x < width - 1 && !shapeHandler.rooms().contains(grid[x + 1][y])) nonSameNeighbors++;
                    if (y > 0 && !shapeHandler.rooms().contains(grid[x][y - 1])) nonSameNeighbors++;
                    if (y < height - 1 && !shapeHandler.rooms().contains(grid[x][y + 1])) nonSameNeighbors++;
                    if (x == 0 || x == width - 1) nonSameNeighbors++;
                    if (y == 0 || y == height - 1) nonSameNeighbors++;
                    if (nonSameNeighbors >= 3) {
                        edge = possible;
                        break;
                    }
                }
            }

            if (edge == null) {
                continue;
            }

            processedRooms.addAll(shapeHandler.rooms());
            decoupleShape(shapeHandler, edge);
            newlyCreatedRooms.add(edge);
            remaining--;
        }

        return newlyCreatedRooms;
    }

    private boolean isActiveHandler(RoomShapeHandler handler) {
        if (handler == null || handler.rooms().isEmpty()) {
            return false;
        }
        return shapeHandlers.get(handler.rooms().get(0)) == handler;
    }

    private void decoupleShape(RoomShapeHandler shapeHandler, Room roomToDecouple) {
        for (Room room : shapeHandler.rooms()) {
            shapeHandlers.remove(room);
        }

        List<Room> rooms = new ArrayList<>(shapeHandler.rooms());
        rooms.remove(roomToDecouple);
        GridPoint[] points = rooms.stream().map(Room::position).toArray(GridPoint[]::new);

        boolean makeMultipleSingles = false;
        if (points.length == 2) {
            GridPoint p1 = points[0];
            GridPoint p2 = points[1];
            if (p1.x() != p2.x() && p1.y() != p2.y()) {
                makeMultipleSingles = true;
            }
        }

        if (!makeMultipleSingles) {
            RoomShape.ShapeIdentification newShape;
            if (points.length == 1) {
                newShape = new RoomShape.ShapeIdentification(RoomShape.SINGLE, 0);
            } else {
                newShape = RoomShape.identify(points);
            }

            RoomShapeHandler newShapeHandler = new RoomShapeHandler(newShape.shape(), newShape.rotation());
            for (Room room : rooms) {
                room.setShape(newShape.shape());
                newShapeHandler.addRoom(room);
                shapeHandlers.put(room, newShapeHandler);
            }

            RoomShapeHandler edgeHandler = new RoomShapeHandler(RoomShape.SINGLE, 0);
            roomToDecouple.setShape(RoomShape.SINGLE);
            edgeHandler.addRoom(roomToDecouple);
            shapeHandlers.put(roomToDecouple, edgeHandler);

            Room closest = getClosestRoom(roomToDecouple, rooms);
            connectRooms(roomToDecouple, closest);
        } else {
            RoomShapeHandler edgeHandler = new RoomShapeHandler(RoomShape.SINGLE, 0);
            roomToDecouple.setShape(RoomShape.SINGLE);
            edgeHandler.addRoom(roomToDecouple);
            shapeHandlers.put(roomToDecouple, edgeHandler);

            Room closest = getClosestRoom(roomToDecouple, rooms);
            connectRooms(roomToDecouple, closest);

            for (Room room : rooms) {
                RoomShapeHandler singleHandler = new RoomShapeHandler(RoomShape.SINGLE, 0);
                room.setShape(RoomShape.SINGLE);
                singleHandler.addRoom(room);
                shapeHandlers.put(room, singleHandler);
            }
        }
    }

    private Room getClosestRoom(Room roomToDecouple, List<Room> rooms) {
        Room closest = null;
        double minDistance = Double.MAX_VALUE;
        for (Room room : rooms) {
            GridPoint roomCoords = room.position();
            GridPoint decoupleCoords = roomToDecouple.position();
            double distance = roomCoords.distance(decoupleCoords);
            if (distance < minDistance
                    && (roomCoords.x() == decoupleCoords.x() || roomCoords.y() == decoupleCoords.y())) {
                minDistance = distance;
                closest = room;
            }
        }
        if (closest == null) {
            throw new RuntimeException("Failed to find closest room");
        }
        return closest;
    }

    private void connectRooms(Room a, Room b) {
        a.connect(b);
        b.connect(a);
    }

    private boolean validateLayout() {
        Room spawn = findRoom(RoomType.SPAWN);
        Room blood = findRoom(RoomType.BLOOD);
        if (spawn == null || blood == null) {
            return false;
        }
        if (mainPath == null || mainPath.isEmpty()
                || mainPath.getFirst() != spawn || mainPath.getLast() != blood) {
            return false;
        }

        int fairyOnPath = 0;
        for (Room room : mainPath) {
            if (room.type() == RoomType.FAIRY) {
                fairyOnPath++;
            }
        }

        int totalFairy = 0;
        Map<RoomType, Integer> actualCounts = new HashMap<>();
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                Room room = grid[x][y];
                actualCounts.merge(room.type(), 1, Integer::sum);
                if (room.type() == RoomType.FAIRY) {
                    totalFairy++;
                }
            }
        }
        if (totalFairy != 1 || fairyOnPath != 1) {
            return false;
        }

        for (Map.Entry<RoomType, Integer> entry : specialRequirements.entrySet()) {
            RoomType type = entry.getKey();
            int expected = entry.getValue();
            int actual = actualCounts.getOrDefault(type, 0);
            if (actual != expected) {
                return false;
            }
            if (expected > 0) {
                for (int x = 0; x < width; x++) {
                    for (int y = 0; y < height; y++) {
                        Room room = grid[x][y];
                        if (room.type() != type) continue;
                        RoomShapeHandler handler = shapeHandlers.get(room);
                        if (handler == null || handler.shape() != RoomShape.SINGLE) {
                            return false;
                        }
                        if (room.connections().size() > 1) {
                            return false;
                        }
                    }
                }
            }
        }

        Map<Room, Object> keyOf = new HashMap<>();
        Map<Object, List<Room>> nodes = new LinkedHashMap<>();
        collectNodes(keyOf, nodes);
        for (int i = 0; i < mainPath.size() - 1; i++) {
            Room a = mainPath.get(i);
            Room b = mainPath.get(i + 1);
            if (!a.connections().contains(b) && !keyOf.get(a).equals(keyOf.get(b))) {
                return false;
            }
        }

        return isLayoutConnected();
    }

    // --- Output / Accessors ---

    public void printGrid(long seed) {
        System.out.printf("Rooms seed %d%n", seed);
        Map<Room, String> labels = new HashMap<>();
        Set<RoomShapeHandler> seen = new LinkedHashSet<>();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Room room = grid[x][y];
                if (labels.containsKey(room)) continue;
                RoomShapeHandler handler = shapeHandlers.get(room);

                String label;
                if (room.type() != RoomType.NORMAL) {
                    String name = room.type().name();
                    label = name.substring(0, 1).toLowerCase() + name.substring(1).toLowerCase();
                } else if (handler != null && !seen.contains(handler)) {
                    seen.add(handler);
                    label = handler.shape().prefix();
                    for (Room r : handler.rooms()) labels.put(r, label);
                    continue;
                } else if (handler != null) {
                    continue;
                } else {
                    label = "1x1";
                }
                labels.put(room, label);
            }
        }

        for (int y = 0; y < height; y++) {
            StringBuilder roomLine = new StringBuilder();
            StringBuilder connLine = new StringBuilder();

            for (int x = 0; x < width; x++) {
                Room room = grid[x][y];
                String label = labels.getOrDefault(room, "???");
                roomLine.append(String.format("%-7s", "[" + label + "]"));

                if (x < width - 1) {
                    Room right = grid[x + 1][y];
                    boolean sameShape = shapeHandlers.get(room) != null
                            && shapeHandlers.get(room) == shapeHandlers.get(right);
                    boolean connected = room.connections().contains(right) || sameShape;
                    roomLine.append(connected ? "---" : "   ");
                }

                if (y < height - 1) {
                    Room below = grid[x][y + 1];
                    boolean sameShape = shapeHandlers.get(room) != null
                            && shapeHandlers.get(room) == shapeHandlers.get(below);
                    boolean connected = room.connections().contains(below) || sameShape;
                    String pad = connected ? "  |  " : "     ";
                    connLine.append(String.format("%-7s", pad));
                    if (x < width - 1) connLine.append("   ");
                }
            }

            System.out.println(roomLine);
            if (connLine.length() > 0) System.out.println(connLine);
        }
    }

    public Room[][] grid() {
        return grid;
    }

    /**
     * Legacy square-grid accessor. For rectangular floors use {@link #width()} / {@link #height()}.
     */
    public int gridSize() {
        return Math.max(width, height);
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public List<Room> mainPath() {
        return mainPath;
    }

    public LinkedHashMap<Room, RoomShapeHandler> shapeHandlers() {
        return shapeHandlers;
    }

    public DungeonConfig config() {
        return config;
    }

    public Room spawnRoom() {
        return findRoom(RoomType.SPAWN);
    }

    public Room bloodRoom() {
        return findRoom(RoomType.BLOOD);
    }

    private Room roomAt(GridPoint point) {
        return grid[point.x()][point.y()];
    }

    private Room findRoom(RoomType type) {
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                if (grid[x][y].type() == type) {
                    return grid[x][y];
                }
            }
        }
        return null;
    }
}
