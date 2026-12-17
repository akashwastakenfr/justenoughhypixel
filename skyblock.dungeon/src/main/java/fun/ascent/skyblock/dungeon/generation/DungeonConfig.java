package fun.ascent.skyblock.dungeon.generation;

import fun.ascent.skyblock.dungeon.DungeonFloor;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

public record DungeonConfig(DungeonFloor floor, int width, int height, Map<RoomType, Integer> specialRoomRequirements) {

    public DungeonConfig {
        Objects.requireNonNull(floor, "floor");
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Invalid dungeon grid size: " + width + "x" + height);
        }
        Objects.requireNonNull(specialRoomRequirements, "specialRoomRequirements");
        specialRoomRequirements = Collections.unmodifiableMap(new LinkedHashMap<>(specialRoomRequirements));
    }

    public DungeonConfig(DungeonFloor floor) {
        this(floor, widthFor(floor), heightFor(floor), defaultRequirements(floor));
    }

    /**
     * Compatibility constructor for square configurations.
     */
    public DungeonConfig(DungeonFloor floor, int gridSize, Map<RoomType, Integer> specialRoomRequirements) {
        this(floor, gridSize, gridSize, specialRoomRequirements);
    }

    /**
     * Legacy accessor. Prefer {@link #width()} and {@link #height()} for rectangular floors.
     */
    public int gridSize() {
        return Math.max(width, height);
    }

    public static DungeonConfig defaultConfig() {
        return new DungeonConfig(DungeonFloor.FLOOR_7);
    }

    private static int widthFor(DungeonFloor floor) {
        return switch (floor) {
            case ENTRANCE, FLOOR_1, MASTER_1 -> 4;
            case FLOOR_2, FLOOR_3, MASTER_2, MASTER_3 -> 5;
            case FLOOR_4, FLOOR_5, FLOOR_6, FLOOR_7,
                 MASTER_4, MASTER_5, MASTER_6, MASTER_7 -> 6;
        };
    }

    private static int heightFor(DungeonFloor floor) {
        return switch (floor) {
            case ENTRANCE -> 4;
            case FLOOR_1, FLOOR_2, FLOOR_3, FLOOR_4, FLOOR_5,
                 MASTER_1, MASTER_2, MASTER_3, MASTER_4, MASTER_5 -> 5;
            case FLOOR_6, FLOOR_7, MASTER_6, MASTER_7 -> 6;
        };
    }

    private static Map<RoomType, Integer> defaultRequirements(DungeonFloor floor) {
        int puzzleCount = 2 + ThreadLocalRandom.current().nextInt(4); // 2..5
        int minibossCount = 1;
        int trapCount = hasTrap(floor) ? 1 : 0;

        Map<RoomType, Integer> requirements = new LinkedHashMap<>();
        requirements.put(RoomType.PUZZLE, puzzleCount);
        requirements.put(RoomType.MINIBOSS, minibossCount);
        requirements.put(RoomType.TRAP, trapCount);
        return requirements;
    }

    private static boolean hasTrap(DungeonFloor floor) {
        return switch (floor) {
            case ENTRANCE, FLOOR_1, FLOOR_2, MASTER_1, MASTER_2 -> false;
            default -> true;
        };
    }
}
