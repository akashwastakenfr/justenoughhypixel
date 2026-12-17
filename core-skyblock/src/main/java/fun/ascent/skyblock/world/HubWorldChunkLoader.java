package fun.ascent.skyblock.world;

import net.minestom.server.instance.Chunk;
import net.minestom.server.instance.ChunkLoader;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.Section;
import net.minestom.server.instance.block.Block;
import net.minestom.server.instance.palette.Palette;

/**
 * Wraps the hub world loader and voids everything outside the SkyBlock hub
 * island bounds (plus pure ocean chunks) so the Hub floats in the void like
 * Hypixel instead of showing the surrounding vanilla ocean.
 */
public final class HubWorldChunkLoader implements ChunkLoader {

    private static final int MIN_HUB_X = -336;
    private static final int MAX_HUB_X = 260;
    private static final int MIN_HUB_Z = -252;
    private static final int MAX_HUB_Z = 232;

    private final ChunkLoader delegate;

    public HubWorldChunkLoader(ChunkLoader delegate) {
        this.delegate = delegate;
    }

    @Override
    public void loadInstance(Instance instance) {
        delegate.loadInstance(instance);
    }

    @Override
    public Chunk loadChunk(Instance instance, int chunkX, int chunkZ) {
        Chunk chunk = delegate.loadChunk(instance, chunkX, chunkZ);
        if (chunk == null) return null;
        try {
            int minX = chunkX << 4;
            int minZ = chunkZ << 4;
            boolean outsideBounds = minX + 15 < MIN_HUB_X || minX > MAX_HUB_X
                    || minZ + 15 < MIN_HUB_Z || minZ > MAX_HUB_Z;
            if (outsideBounds || isOceanChunk(chunk)) {
                clearChunk(chunk);
            }
        } catch (Exception ignored) {}
        return chunk;
    }

    private static boolean isOceanChunk(Chunk chunk) {
        Section seaLevel = chunk.getSectionAt(62);
        if (seaLevel == null) return false;
        Palette palette = seaLevel.blockPalette();
        int waterId = Block.WATER.stateId();
        int waterCount = 0;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int state = palette.get(x, 62 & 15, z);
                if (state == waterId) waterCount++;
            }
        }
        return waterCount >= 96; // ~37% of the chunk covered by sea-level water
    }

    private static void clearChunk(Chunk chunk) {
        for (Section section : chunk.getSections()) {
            Palette palette = section.blockPalette();
            if (!palette.isEmpty()) palette.fill(0);
        }
    }

    @Override
    public void saveChunk(Chunk chunk) {
        delegate.saveChunk(chunk);
    }

    @Override
    public void saveChunks(java.util.Collection<Chunk> chunks) {
        delegate.saveChunks(chunks);
    }

    @Override
    public boolean supportsParallelSaving() {
        return delegate.supportsParallelSaving();
    }

    @Override
    public boolean supportsParallelLoading() {
        return delegate.supportsParallelLoading();
    }

    @Override
    public void saveInstance(Instance instance) {
        delegate.saveInstance(instance);
    }

    @Override
    public void unloadChunk(Chunk chunk) {
        delegate.unloadChunk(chunk);
    }
}
