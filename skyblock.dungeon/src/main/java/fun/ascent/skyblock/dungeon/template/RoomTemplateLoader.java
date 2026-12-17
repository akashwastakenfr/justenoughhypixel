package fun.ascent.skyblock.dungeon.template;

import fun.ascent.skyblock.dungeon.generation.RoomShape;
import fun.ascent.skyblock.dungeon.generation.RoomType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Loads and categorizes .droom templates. Corrupt/truncated files are skipped
 * with a log line instead of aborting the whole dungeon load. The loaded
 * indexes are published as an immutable snapshot so concurrent lookups are safe.
 */
public class RoomTemplateLoader {

    private record Snapshot(Map<String, RoomTemplate> allTemplates,
                            Map<RoomShape, List<RoomTemplate>> byShape,
                            Map<RoomType, List<RoomTemplate>> byType) {
        static Snapshot empty() {
            return new Snapshot(Map.of(), emptyShapeMap(), emptyTypeMap());
        }

        private static Map<RoomShape, List<RoomTemplate>> emptyShapeMap() {
            Map<RoomShape, List<RoomTemplate>> map = new EnumMap<>(RoomShape.class);
            for (RoomShape shape : RoomShape.values()) map.put(shape, List.of());
            return map;
        }

        private static Map<RoomType, List<RoomTemplate>> emptyTypeMap() {
            Map<RoomType, List<RoomTemplate>> map = new EnumMap<>(RoomType.class);
            for (RoomType type : RoomType.values()) map.put(type, List.of());
            return map;
        }
    }

    private volatile Snapshot snapshot = Snapshot.empty();

    public void loadAll(Path directory) throws IOException {
        if (directory == null || !Files.isDirectory(directory)) {
            throw new IOException("Dungeon room template directory does not exist: " + directory);
        }

        Map<String, RoomTemplate> allTemplates = new HashMap<>();
        Map<RoomShape, List<RoomTemplate>> byShape = new EnumMap<>(RoomShape.class);
        Map<RoomType, List<RoomTemplate>> byType = new EnumMap<>(RoomType.class);
        for (RoomShape shape : RoomShape.values()) byShape.put(shape, new ArrayList<>());
        for (RoomType type : RoomType.values()) byType.put(type, new ArrayList<>());

        List<Path> files;
        try (var stream = Files.list(directory)) {
            files = stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".droom"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        }

        int skipped = 0;
        for (Path file : files) {
            try {
                // 1x1-Admin.droom is an 18-byte empty placeholder in the original assets.
                if (isPlaceholder(file)) {
                    skipped++;
                    continue;
                }
                RoomTemplate template = RoomTemplate.load(file);
                if (allTemplates.containsKey(template.name())) {
                    skipped++;
                    System.err.println("[Dungeon] Skipping duplicate template name: " + file.getFileName());
                    continue;
                }
                allTemplates.put(template.name(), template);
                categorize(template, byShape, byType);
            } catch (IOException | RuntimeException e) {
                skipped++;
                System.err.println("[Dungeon] Skipping corrupt template: " + file.getFileName() + " - " + e.getMessage());
            }
        }

        Snapshot next = new Snapshot(
                Map.copyOf(allTemplates),
                freezeShapeMap(byShape),
                freezeTypeMap(byType));
        snapshot = next;

        System.out.printf("[Dungeon] Loaded %d room templates (skipped %d): 1x1=%d 1x2=%d 1x3=%d 1x4=%d 2x2=%d L=%d puzzle=%d miniboss=%d trap=%d%n",
                allTemplates.size(),
                skipped,
                byShape.get(RoomShape.SINGLE).size(),
                byShape.get(RoomShape.DOUBLE).size(),
                byShape.get(RoomShape.TRIPLE).size(),
                byShape.get(RoomShape.QUAD).size(),
                byShape.get(RoomShape.SQUARE).size(),
                byShape.get(RoomShape.L_SHAPE).size(),
                byType.get(RoomType.PUZZLE).size(),
                byType.get(RoomType.MINIBOSS).size(),
                byType.get(RoomType.TRAP).size());
    }

    /** True only for the 18-byte DROOM v1 header with zero dimensions (shipped 1x1-Admin placeholder). */
    private static boolean isPlaceholder(Path file) {
        try {
            if (Files.size(file) != 18) return false;
            byte[] header = Files.readAllBytes(file);
            if (header.length != 18) return false;
            if (header[0] != 'D' || header[1] != 'R' || header[2] != 'O' || header[3] != 'O' || header[4] != 'M'
                    || header[5] != 1) return false;
            return header[6] == 0 && header[7] == 0 && header[8] == 0 && header[9] == 0
                    && header[10] == 0 && header[11] == 0 && header[12] == 0 && header[13] == 0
                    && header[14] == 0 && header[15] == 0 && header[16] == 0 && header[17] == 0;
        } catch (IOException e) {
            return false;
        }
    }

    private static Map<RoomShape, List<RoomTemplate>> freezeShapeMap(Map<RoomShape, List<RoomTemplate>> source) {
        Map<RoomShape, List<RoomTemplate>> frozen = new EnumMap<>(RoomShape.class);
        for (Map.Entry<RoomShape, List<RoomTemplate>> entry : source.entrySet()) {
            frozen.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        return frozen;
    }

    private static Map<RoomType, List<RoomTemplate>> freezeTypeMap(Map<RoomType, List<RoomTemplate>> source) {
        Map<RoomType, List<RoomTemplate>> frozen = new EnumMap<>(RoomType.class);
        for (Map.Entry<RoomType, List<RoomTemplate>> entry : source.entrySet()) {
            frozen.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        return frozen;
    }

    private static void categorize(RoomTemplate template,
                                   Map<RoomShape, List<RoomTemplate>> byShape,
                                   Map<RoomType, List<RoomTemplate>> byType) {
        String name = template.name();

        if (name.startsWith("Puzzle-")) { byType.get(RoomType.PUZZLE).add(template); return; }
        if (name.startsWith("Miniboss-")) { byType.get(RoomType.MINIBOSS).add(template); return; }
        if (name.startsWith("Special-Trap")) { byType.get(RoomType.TRAP).add(template); return; }
        if (name.startsWith("Special-") || name.startsWith("Fairy")) return;
        if (name.endsWith("Door") || name.contains("Door-")) return;

        if (name.startsWith("1x1-")) byShape.get(RoomShape.SINGLE).add(template);
        else if (name.startsWith("1x2-")) byShape.get(RoomShape.DOUBLE).add(template);
        else if (name.startsWith("1x3-")) byShape.get(RoomShape.TRIPLE).add(template);
        else if (name.startsWith("1x4-")) byShape.get(RoomShape.QUAD).add(template);
        else if (name.startsWith("2x2-")) byShape.get(RoomShape.SQUARE).add(template);
        else if (name.startsWith("L-")) byShape.get(RoomShape.L_SHAPE).add(template);
    }

    public RoomTemplate get(String name) {
        return snapshot.allTemplates().get(name);
    }

    public RoomTemplate pickForShape(Random random, RoomShape shape, Set<String> used) {
        return pickUnique(random, snapshot.byShape().get(shape), used);
    }

    public RoomTemplate pickForType(Random random, RoomType type, Set<String> used) {
        return pickUnique(random, snapshot.byType().get(type), used);
    }

    public List<RoomTemplate> getByShape(RoomShape shape) {
        return snapshot.byShape().getOrDefault(shape, List.of());
    }

    public List<RoomTemplate> getByType(RoomType type) {
        return snapshot.byType().getOrDefault(type, List.of());
    }

    private RoomTemplate pickUnique(Random random, List<RoomTemplate> pool, Set<String> used) {
        if (pool == null || pool.isEmpty()) return null;

        List<RoomTemplate> available = pool.stream()
                .filter(t -> !used.contains(t.name()))
                .toList();

        if (available.isEmpty()) {
            return pool.get(random.nextInt(pool.size()));
        }

        RoomTemplate picked = available.get(random.nextInt(available.size()));
        used.add(picked.name());
        return picked;
    }
}
