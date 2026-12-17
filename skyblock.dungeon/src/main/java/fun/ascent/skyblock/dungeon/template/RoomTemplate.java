package fun.ascent.skyblock.dungeon.template;

import net.minestom.server.instance.Chunk;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.Section;
import net.minestom.server.instance.block.Block;
import net.minestom.server.instance.palette.Palette;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Dungeon room template.
 *
 * <p>Template metadata (dimensions + door markers) is kept in memory for every
 * loaded template. The block payload is converted lazily into a compact,
 * palette-indexed, rotated-ready form and kept in a global memory-bounded LRU
 * cache so low-memory machines do not need to hold every multi-megabyte room
 * at once, while repeated pastes avoid re-reading/re-scanning the file.</p>
 *
 * <p>Rotation convention: {@code rotation} is a clockwise rotation viewed from
 * above, 90 degrees per step: north -> east -> south -> west. The coordinate
 * mapping in {@link #paste} and block-state rotation in
 * {@link #rotateBlockState} both use this same convention.</p>
 */
public class RoomTemplate {

    private static final int MAGIC_LENGTH = 5;
    private static final byte[] MAGIC = {'D', 'R', 'O', 'O', 'M'};
    private static final int HEADER_LENGTH = 18; // magic(5) + version(1) + 3 ints
    private static final String[] FACING_CW = {"north", "east", "south", "west"};
    private static final String[] RAIL_CURVES = {"north_east", "north_west", "south_east", "south_west"};

    private static final int MARKER_SCHEM_Y = 131;

    public static final int DOOR_NONE = 0;
    public static final int DOOR_OPTIONAL = 1;
    public static final int DOOR_REQUIRED = 2;

    // Sanity limits for .droom payloads (largest shipped room is 63x384x63).
    private static final int MAX_SIDE = 256;
    private static final int MAX_HEIGHT = 512;
    private static final long MAX_BLOCKS = 4_000_000L;
    /** Minestom 1.21 block state ids are well below this; used both for validation and cache sizing. */
    public static final int MAX_STATE_ID = 65_536;

    // Cleaned state id cache (stateId -> stateId with waterlogged stripped). Benign races:
    // every writer computes the same deterministic value and int writes are atomic.
    private static final int[] CLEAN_STATE_CACHE = new int[MAX_STATE_ID];

    // Global bounded LRU cache of compact template payloads. Each entry is roughly
    // 1-2 bytes per block (palette indices) plus a tiny rotated palette table.
    private static final long CACHE_BUDGET_BYTES = Math.max(0L, Long.getLong("dungeon.templateCacheMB", 24L)) * 1024L * 1024L;
    private static final Object CACHE_LOCK = new Object();
    private static final LinkedHashMap<Path, BlockData> CACHE = new LinkedHashMap<>(32, 0.75f, true);
    private static long cacheBytes = 0L;

    private final String name;
    private final int width;
    private final int height;
    private final int length;
    private final int[] doorMarkers;
    private final Path file;

    private RoomTemplate(String name, int width, int height, int length, Path file, int[] doorMarkers) {
        this.name = name;
        this.width = width;
        this.height = height;
        this.length = length;
        this.file = file.toAbsolutePath().normalize();
        this.doorMarkers = doorMarkers;
    }

    private static int[] detectDoorMarkers(int width, int height, int length, Path file) throws IOException {
        if (MARKER_SCHEM_Y >= height) return null;

        int[] markers = new int[4];
        int centerX = width / 2;
        int centerZ = length / 2;

        int[][] coords = {
                {centerX, MARKER_SCHEM_Y, 0},
                {width - 1, MARKER_SCHEM_Y, centerZ},
                {centerX, MARKER_SCHEM_Y, length - 1},
                {0, MARKER_SCHEM_Y, centerZ}
        };

        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            for (int i = 0; i < 4; i++) {
                int x = coords[i][0];
                int y = coords[i][1];
                int z = coords[i][2];
                long index = ((long) y * length + z) * width + x;
                raf.seek(HEADER_LENGTH + index * 4L);
                int stateId = raf.readInt();
                markers[i] = classifyMarkerState(stateId);
            }
        }

        for (int m : markers) {
            if (m != DOOR_NONE) return markers;
        }
        return null;
    }

    private static int classifyMarkerState(int stateId) {
        if (stateId <= 0) return DOOR_NONE;
        Block block = Block.fromStateId(stateId);
        if (block == null) return DOOR_NONE;
        if (block.compare(Block.CARVED_PUMPKIN) || block.compare(Block.PUMPKIN)) return DOOR_REQUIRED;
        if (block.compare(Block.END_STONE)) return DOOR_OPTIONAL;
        return DOOR_NONE;
    }

    public int[] doorMarkers() { return doorMarkers; }

    /**
     * Reads template metadata (dimensions, file length, magic/version, door markers)
     * from disk and validates it. Throws IOException on corrupt/truncated files.
     */
    public static RoomTemplate load(Path file) throws IOException {
        String name = file.getFileName().toString().replace(".droom", "");
        long fileSize = Files.size(file);
        if (fileSize < HEADER_LENGTH) {
            throw new IOException("Truncated .droom header (" + fileSize + " bytes): " + file.getFileName());
        }

        int width, height, length;
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            byte[] header = new byte[HEADER_LENGTH];
            raf.readFully(header);
            byte[] expected = MAGIC;
            for (int i = 0; i < MAGIC_LENGTH; i++) {
                if (header[i] != expected[i]) throw new IOException("Invalid .droom magic: " + file.getFileName());
            }
            if (header[5] != 1) throw new IOException("Unsupported .droom version: " + header[5]);

            ByteBuffer buf = ByteBuffer.wrap(header, 6, 12).order(ByteOrder.BIG_ENDIAN);
            width = buf.getInt();
            height = buf.getInt();
            length = buf.getInt();
        }

        validateDimensions(width, height, length, file);
        long expectedSize = HEADER_LENGTH + 4L * width * height * length;
        if (fileSize != expectedSize) {
            throw new IOException("Invalid .droom length " + fileSize + " (expected " + expectedSize + "): " + file.getFileName());
        }

        int[] markers = detectDoorMarkers(width, height, length, file);
        return new RoomTemplate(name, width, height, length, file, markers);
    }

    private static void validateDimensions(int width, int height, int length, Path file) throws IOException {
        if (width <= 0 || height <= 0 || length <= 0) {
            throw new IOException("Invalid .droom dimensions " + width + "x" + height + "x" + length + " in " + file.getFileName());
        }
        if (width > MAX_SIDE || length > MAX_SIDE || height > MAX_HEIGHT) {
            throw new IOException("Unreasonable .droom dimensions " + width + "x" + height + "x" + length + " in " + file.getFileName());
        }
        long blocks = (long) width * height * length;
        if (blocks > MAX_BLOCKS) {
            throw new IOException("Oversized .droom payload (" + blocks + " blocks): " + file.getFileName());
        }
    }

    private BlockData getBlockData() throws IOException {
        synchronized (CACHE_LOCK) {
            BlockData cached = CACHE.get(file);
            if (cached != null) return cached;
        }

        BlockData loaded = loadBlockData(file, width, height, length);

        if (CACHE_BUDGET_BYTES <= 0) return loaded;
        synchronized (CACHE_LOCK) {
            BlockData previous = CACHE.get(file);
            if (previous != null) return previous;
            CACHE.put(file, loaded);
            cacheBytes += loaded.estimatedBytes;
            Iterator<Map.Entry<Path, BlockData>> it = CACHE.entrySet().iterator();
            while (cacheBytes > CACHE_BUDGET_BYTES && CACHE.size() > 1 && it.hasNext()) {
                Map.Entry<Path, BlockData> eldest = it.next();
                if (eldest.getValue() == loaded) break;
                cacheBytes -= eldest.getValue().estimatedBytes;
                it.remove();
            }
        }
        return loaded;
    }

    private static int cleanStateId(int stateId) {
        if (stateId <= 0) return 0;
        int cached = CLEAN_STATE_CACHE[stateId];
        if (cached != 0) return cached;
        Block block = Block.fromStateId(stateId);
        int cleaned = stateId;
        if (block != null && "true".equals(block.getProperty("waterlogged"))) {
            cleaned = block.withProperty("waterlogged", "false").stateId();
        }
        CLEAN_STATE_CACHE[stateId] = cleaned;
        return cleaned;
    }

    private static int rotateStateId(int stateId, int rotation) {
        if (rotation == 0 || stateId == 0) return stateId;
        Block block = Block.fromStateId(stateId);
        if (block == null) return stateId;
        block = rotateBlockState(block, rotation);
        if ("true".equals(block.getProperty("waterlogged"))) {
            block = block.withProperty("waterlogged", "false");
        }
        return block.stateId();
    }

    /**
     * Reads the .droom payload once and converts it into a compact palette-indexed
     * representation with pre-rotated state palettes for rotations 0..3.
     */
    private static BlockData loadBlockData(Path file, int width, int height, int length) throws IOException {
        long fileSize = Files.size(file);
        long expectedSize = HEADER_LENGTH + 4L * width * height * length;
        if (fileSize != expectedSize) {
            throw new IOException("Template changed or truncated: " + file.getFileName());
        }
        int blockCount = width * height * length;

        int[] paletteList = new int[256];
        int paletteSize = 1; // index 0 = air
        short[] stateToPalette = new short[MAX_STATE_ID];
        byte[] idx8 = new byte[blockCount];
        short[] idx16 = null;

        ByteBuffer buffer = ByteBuffer.allocate(64 * 1024).order(ByteOrder.BIG_ENDIAN);
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ)) {
            ByteBuffer header = ByteBuffer.allocate(HEADER_LENGTH);
            readFully(channel, header);
            header.flip();
            byte[] magic = new byte[MAGIC_LENGTH];
            header.get(magic);
            for (int i = 0; i < MAGIC_LENGTH; i++) {
                if (magic[i] != MAGIC[i]) {
                    throw new IOException("Invalid .droom magic: " + file.getFileName());
                }
            }
            if (header.get() != 1) throw new IOException("Unsupported .droom version: " + file.getFileName());
            int w = header.getInt();
            int h = header.getInt();
            int l = header.getInt();
            if (w != width || h != height || l != length) {
                throw new IOException("Template header changed on disk: " + file.getFileName());
            }

            buffer.clear();
            buffer.limit(0);
            for (int i = 0; i < blockCount; i++) {
                if (buffer.remaining() < 4) {
                    buffer.compact();
                    readFully(channel, buffer);
                    buffer.flip();
                    if (buffer.remaining() < 4) throw new IOException("Truncated .droom payload: " + file.getFileName());
                }
                int rawId = buffer.getInt();
                if (rawId < 0 || rawId >= MAX_STATE_ID) {
                    throw new IOException("Invalid block state " + rawId + " in " + file.getFileName());
                }
                if (rawId == 0) {
                    idx8[i] = 0;
                    continue;
                }
                int cleaned = cleanStateId(rawId);
                if (cleaned == 0) {
                    idx8[i] = 0;
                    continue;
                }
                if (cleaned >= MAX_STATE_ID) {
                    throw new IOException("Invalid cleaned block state " + cleaned + " in " + file.getFileName());
                }
                int p = stateToPalette[cleaned];
                if (p == 0) {
                    Block block = Block.fromStateId(cleaned);
                    if (block == null) {
                        throw new IOException("Unknown block state " + cleaned + " in " + file.getFileName());
                    }
                    p = paletteSize++;
                    if (p >= MAX_STATE_ID) throw new IOException("Too many unique block states in " + file.getFileName());
                    stateToPalette[cleaned] = (short) p;
                    if (p >= paletteList.length) {
                        paletteList = java.util.Arrays.copyOf(paletteList, paletteList.length * 2);
                    }
                    paletteList[p] = cleaned;
                    if (p >= 256 && idx16 == null) {
                        idx16 = new short[blockCount];
                        for (int j = 0; j < i; j++) idx16[j] = (short) (idx8[j] & 0xFF);
                        idx8 = null;
                    }
                }
                if (idx16 != null) idx16[i] = (short) p;
                else idx8[i] = (byte) p;
            }
        } catch (RuntimeException e) {
            throw new IOException("Corrupt .droom payload in " + file.getFileName() + ": " + e.getMessage(), e);
        }

        int[] palette = java.util.Arrays.copyOf(paletteList, paletteSize);
        int[][] rotated = new int[4][paletteSize];
        System.arraycopy(palette, 0, rotated[0], 0, paletteSize);
        for (int r = 1; r < 4; r++) {
            for (int p = 1; p < paletteSize; p++) {
                rotated[r][p] = rotateStateId(palette[p], r);
            }
        }

        long bytes = (idx16 != null ? (long) blockCount * 2 : (long) blockCount) + (long) palette.length * 4L * 5L + 256L;
        return new BlockData(palette, idx8, idx16, rotated, bytes);
    }

    private static void readFully(FileChannel channel, ByteBuffer dst) throws IOException {
        while (dst.hasRemaining()) {
            int n = channel.read(dst);
            if (n < 0) break;
        }
    }

    /** Immutable compact template payload. Thread-safe for concurrent pastes. */
    private static final class BlockData {
        final int[] palette;
        final byte[] idx8;
        final short[] idx16;
        final int[][] rotated;
        final long estimatedBytes;

        BlockData(int[] palette, byte[] idx8, short[] idx16, int[][] rotated, long estimatedBytes) {
            this.palette = palette;
            this.idx8 = idx8;
            this.idx16 = idx16;
            this.rotated = rotated;
            this.estimatedBytes = estimatedBytes;
        }
    }

    public void paste(InstanceContainer instance, int baseX, int baseY, int baseZ) {
        paste(instance, baseX, baseY, baseZ, 0);
    }

    /**
     * Fast paste using direct section palette writes with on-the-fly rotation.
     * Chunks MUST be pre-loaded before calling this method.
     *
     * <p>The rotated target bounding box is cleared first (whole-section fill
     * when a section lies completely inside the box, otherwise only the
     * intersecting cells) and then only non-air template cells are written.
     * Fully covered sections are safe to fill because they lie entirely inside
     * this template's footprint; sections shared with neighbouring rooms only
     * get their in-box sub-region cleared.</p>
     */
    public void paste(InstanceContainer instance, int baseX, int baseY, int baseZ, int rotation) {
        rotation = rotation & 3;
        int pasteW = (rotation % 2 == 0) ? width : length;
        int pasteL = (rotation % 2 == 0) ? length : width;

        BlockData data;
        try {
            data = getBlockData();
        } catch (IOException | RuntimeException e) {
            System.err.println("[Dungeon] Failed to load template " + name + ": " + e.getMessage());
            return;
        }

        try {
            clearTargetBox(instance, baseX, baseY, baseZ, pasteW, height, pasteL);

            int[] rotatedPalette = data.rotated[rotation];
            byte[] idx8 = data.idx8;
            short[] idx16 = data.idx16;

            for (int y = 0; y < height; y++) {
                int wy = baseY + y;
                int sectionIndex = wy >> 4;
                int localY = wy & 0xF;
                int yOffset = y * length * width;

                for (int dz = 0; dz < pasteL; dz++) {
                    int wz = baseZ + dz;
                    int cz = wz >> 4;
                    int localZ = wz & 0xF;

                    int lastCx = Integer.MIN_VALUE;
                    Section section = null;

                    for (int dx = 0; dx < pasteW; dx++) {
                        int ox, oz;
                        switch (rotation) {
                            // Clockwise viewed from above: north -> east -> south -> west.
                            case 1  -> { ox = dz; oz = length - 1 - dx; }
                            case 2  -> { ox = width - 1 - dx; oz = length - 1 - dz; }
                            case 3  -> { ox = width - 1 - dz; oz = dx; }
                            default -> { ox = dx; oz = dz; }
                        }

                        int cell = yOffset + oz * width + ox;
                        int p = idx8 != null ? (idx8[cell] & 0xFF) : (idx16[cell] & 0xFFFF);
                        if (p == 0) continue;
                        int stateId = rotatedPalette[p];
                        if (stateId == 0) continue;

                        int wx = baseX + dx;
                        int cx = wx >> 4;
                        if (cx != lastCx) {
                            lastCx = cx;
                            Chunk chunk = instance.getChunk(cx, cz);
                            section = chunk == null ? null : chunk.getSection(sectionIndex);
                        }
                        if (section == null) continue;
                        section.blockPalette().set(wx & 0xF, localY, localZ, stateId);
                    }
                }
            }
        } finally {
            // Data is immutable and owned by the LRU cache; nothing to release here.
        }
    }

    /**
     * Clears the exact target bounding box. Whole chunk sections entirely inside
     * the box are cleared in one {@code fill(0)} call (O(1) per section); sections
     * only partially covered clear just their intersecting cells. Already-empty
     * sections are skipped, so a freshly reset instance costs O(#sections) only.
     */
    private static void clearTargetBox(InstanceContainer instance, int baseX, int baseY, int baseZ,
                                       int sizeX, int sizeY, int sizeZ) {
        int maxX = baseX + sizeX - 1;
        int maxY = baseY + sizeY - 1;
        int maxZ = baseZ + sizeZ - 1;

        int minSX = baseX >> 4, maxSX = maxX >> 4;
        int minSY = baseY >> 4, maxSY = maxY >> 4;
        int minSZ = baseZ >> 4, maxSZ = maxZ >> 4;

        for (int sy = minSY; sy <= maxSY; sy++) {
            int sy0 = sy << 4;
            int y0 = Math.max(baseY, sy0), y1 = Math.min(maxY, sy0 + 15);
            boolean fullY = y0 == sy0 && y1 == sy0 + 15;
            for (int sz = minSZ; sz <= maxSZ; sz++) {
                int sz0 = sz << 4;
                int z0 = Math.max(baseZ, sz0), z1 = Math.min(maxZ, sz0 + 15);
                boolean fullZ = z0 == sz0 && z1 == sz0 + 15;
                for (int sx = minSX; sx <= maxSX; sx++) {
                    Chunk chunk = instance.getChunk(sx, sz);
                    if (chunk == null) continue;
                    Section section = chunk.getSection(sy);
                    if (section == null) continue;
                    Palette palette = section.blockPalette();
                    if (palette.isEmpty() || palette.singleValue() == 0) continue;

                    int sx0 = sx << 4;
                    int x0 = Math.max(baseX, sx0), x1 = Math.min(maxX, sx0 + 15);
                    boolean fullX = x0 == sx0 && x1 == sx0 + 15;
                    if (fullX && fullY && fullZ) {
                        palette.fill(0);
                    } else {
                        for (int y = y0; y <= y1; y++) {
                            int ly = y & 15;
                            for (int z = z0; z <= z1; z++) {
                                int lz = z & 15;
                                for (int x = x0; x <= x1; x++) {
                                    int lx = x & 15;
                                    if (palette.get(lx, ly, lz) != 0) palette.set(lx, ly, lz, 0);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Legacy paste that preloads its own chunks. Used by DroomCommand editor.
     */
    public void pasteWithPreload(InstanceContainer instance, int baseX, int baseY, int baseZ, int rotation) {
        rotation = rotation & 3;
        int pasteW = (rotation % 2 == 0) ? width : length;
        int pasteL = (rotation % 2 == 0) ? length : width;
        preloadChunks(instance, baseX, baseZ, pasteW, pasteL);
        paste(instance, baseX, baseY, baseZ, rotation);
    }

    /**
     * Rotates horizontal block-state properties clockwise ({@code rotation} steps of 90°):
     * facing, axis, 0-15 rotation, rail shape, jigsaw/crafter orientation,
     * wall/connection north-east-south-west properties. Door hinge is relative
     * to facing and is therefore preserved by a pure rotation (only mirroring flips it).
     */
    static Block rotateBlockState(Block block, int rotation) {
        rotation &= 3;
        if (rotation == 0) return block;

        String facing = block.getProperty("facing");
        if (facing != null) {
            String rotated = rotateHorizontalFacing(facing, rotation);
            if (rotated != null) block = block.withProperty("facing", rotated);
        }

        String axis = block.getProperty("axis");
        if (axis != null && (rotation & 1) == 1) {
            if ("x".equals(axis)) block = block.withProperty("axis", "z");
            else if ("z".equals(axis)) block = block.withProperty("axis", "x");
        }

        String signRotation = block.getProperty("rotation");
        if (signRotation != null) {
            try {
                int r = Integer.parseInt(signRotation);
                r = (r + rotation * 4) & 15;
                block = block.withProperty("rotation", String.valueOf(r));
            } catch (NumberFormatException ignored) {}
        }

        // Rails shape (stairs "shape" values such as straight/inner_left stay relative to facing).
        String shape = block.getProperty("shape");
        if (shape != null) {
            String rotatedShape = rotateRailShape(shape, rotation);
            if (rotatedShape != null) block = block.withProperty("shape", rotatedShape);
        }

        // Jigsaw / crafter orientation: "<dir>_<dir>" e.g. north_up, up_north, down_east.
        // Only the horizontal segment(s) rotate; up/down stay as-is.
        String orientation = block.getProperty("orientation");
        if (orientation != null) {
            String[] parts = orientation.split("_");
            boolean changed = false;
            for (int i = 0; i < parts.length; i++) {
                String rotatedDir = rotateHorizontalFacing(parts[i], rotation);
                if (rotatedDir != null) {
                    parts[i] = rotatedDir;
                    changed = true;
                }
            }
            if (changed) block = block.withProperty("orientation", String.join("_", parts));
        }

        // Wall / fence / redstone-wire / vine connection properties.
        String n = block.getProperty("north");
        String e = block.getProperty("east");
        String s = block.getProperty("south");
        String w = block.getProperty("west");
        if (n != null && e != null && s != null && w != null) {
            String[] vals = {n, e, s, w};
            String[] rotated = new String[4];
            for (int i = 0; i < 4; i++) rotated[(i + rotation) & 3] = vals[i];
            block = block.withProperty("north", rotated[0])
                         .withProperty("east", rotated[1])
                         .withProperty("south", rotated[2])
                         .withProperty("west", rotated[3]);
        }

        return block;
    }

    private static String rotateHorizontalFacing(String facing, int rotation) {
        for (int i = 0; i < 4; i++) {
            if (FACING_CW[i].equals(facing)) {
                return FACING_CW[(i + rotation) & 3];
            }
        }
        return null;
    }

    private static String rotateRailShape(String shape, int rotation) {
        rotation &= 3;
        if (rotation == 0) return null;
        if (shape.equals("north_south") || shape.equals("east_west")) {
            if ((rotation & 1) == 0) return null;
            return shape.equals("north_south") ? "east_west" : "north_south";
        }
        if (shape.startsWith("ascending_")) {
            String dir = shape.substring("ascending_".length());
            String rotated = rotateHorizontalFacing(dir, rotation);
            return rotated == null ? null : "ascending_" + rotated;
        }
        for (String curve : RAIL_CURVES) {
            if (curve.equals(shape)) {
                String[] parts = curve.split("_");
                String a = rotateHorizontalFacing(parts[0], rotation);
                String b = rotateHorizontalFacing(parts[1], rotation);
                if (a == null || b == null) return null;
                for (String candidate : RAIL_CURVES) {
                    if (candidate.contains(a) && candidate.contains(b)) return candidate;
                }
            }
        }
        return null;
    }

    private void preloadChunks(InstanceContainer instance, int baseX, int baseZ, int pasteW, int pasteL) {
        int minCX = baseX >> 4;
        int maxCX = (baseX + pasteW - 1) >> 4;
        int minCZ = baseZ >> 4;
        int maxCZ = (baseZ + pasteL - 1) >> 4;

        List<CompletableFuture<Chunk>> futures = new ArrayList<>();
        for (int cx = minCX; cx <= maxCX; cx++) {
            for (int cz = minCZ; cz <= maxCZ; cz++) {
                futures.add(instance.loadChunk(cx, cz));
            }
        }
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
    }

    public String name() { return name; }
    public int width() { return width; }
    public int height() { return height; }
    public int length() { return length; }
}
