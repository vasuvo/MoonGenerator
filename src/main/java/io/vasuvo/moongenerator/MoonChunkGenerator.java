package io.vasuvo.moongenerator;

import io.vasuvo.moongenerator.terrain.ChunkBuffer;
import io.vasuvo.moongenerator.terrain.MoonBlock;
import io.vasuvo.moongenerator.terrain.MoonTerrain;
import io.vasuvo.moongenerator.terrain.TerrainSettings;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Bukkit adapter: hands each chunk to {@link MoonTerrain} and copies the result into the server's
 * chunk. Every vanilla generation step (noise, surface, caves, decorations, structures, mobs) is
 * off, so the terrain is entirely this plugin's. That also means no vanilla trees, lakes, ores or
 * structures appear; ores come from {@link MoonTerrain}'s own veins.
 */
public final class MoonChunkGenerator extends ChunkGenerator {
    private final TerrainSettings settings;
    private final BiomeProvider biomeProvider;
    private final Map<MoonBlock, BlockData> blockData = new EnumMap<>(MoonBlock.class);
    /** Built on first use, because the seed is only known once the world exists. */
    private volatile MoonTerrain terrain;

    public MoonChunkGenerator(TerrainSettings settings, BiomeProvider biomeProvider) {
        this.settings = settings;
        this.biomeProvider = biomeProvider;
        for (MoonBlock block : MoonBlock.values()) {
            blockData.put(block, Material.valueOf(block.name()).createBlockData());
        }
    }

    private MoonTerrain terrain(long seed) {
        MoonTerrain current = terrain;
        if (current == null) {
            synchronized (this) {
                current = terrain;
                if (current == null) {
                    current = new MoonTerrain(seed, settings);
                    terrain = current;
                }
            }
        }
        return current;
    }

    @Override
    public void generateNoise(WorldInfo worldInfo, Random random, int chunkX, int chunkZ, ChunkData chunkData) {
        int minY = chunkData.getMinHeight();
        int maxY = chunkData.getMaxHeight();
        ChunkBuffer buffer = terrain(worldInfo.getSeed()).generateChunk(chunkX, chunkZ, minY, maxY);
        for (int y = minY; y < maxY; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    MoonBlock block = buffer.get(x, y, z);
                    if (block != MoonBlock.AIR) {
                        chunkData.setBlock(x, y, z, blockData.get(block));
                    }
                }
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo worldInfo) {
        return biomeProvider;
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        int surface = terrain(world.getSeed()).surfaceHeight(0, 0, world.getMinHeight(), world.getMaxHeight());
        return new Location(world, 0.5, surface + 1, 0.5);
    }

    @Override
    public boolean shouldGenerateNoise() {
        return false;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return false;
    }

    @Override
    public boolean shouldGenerateCaves() {
        return false;
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return false;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return false;
    }

    @Override
    public boolean shouldGenerateStructures() {
        return false;
    }
}
