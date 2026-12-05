package io.vasuvo.moongenerator;

import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;

import java.util.List;

/**
 * The same biome everywhere. The biome matters for more than looks: Minetorio uses it to decide
 * which resource zones can spawn, and vanilla uses it for mob spawns and sky/fog colour.
 */
final class FixedBiomeProvider extends BiomeProvider {
    private final Biome biome;

    FixedBiomeProvider(Biome biome) {
        this.biome = biome;
    }

    @Override
    public Biome getBiome(WorldInfo worldInfo, int x, int y, int z) {
        return biome;
    }

    @Override
    public List<Biome> getBiomes(WorldInfo worldInfo) {
        return List.of(biome);
    }
}
