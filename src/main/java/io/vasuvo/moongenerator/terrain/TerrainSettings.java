package io.vasuvo.moongenerator.terrain;

import java.util.List;

/**
 * Everything that shapes the terrain. Built from config.yml by the plugin, or from
 * {@link #defaults()} in tests and the preview tool.
 *
 * <p>Changing any of these after a world has been generated leaves seams between old and new
 * chunks, so treat them as fixed once a moon world exists.
 *
 * @param baseHeight         surface height of the lowland "maria" before hills and craters
 * @param highlandRise       extra height of the highlands over the maria
 * @param mariaHills         hill amplitude in the maria (gentle)
 * @param highlandHills      hill amplitude in the highlands (rough)
 * @param craters            whether craters are generated
 * @param craterCellSize     side of the square cell that holds at most one crater (blocks)
 * @param craterChance       chance (0..1) that a cell holds a crater
 * @param craterMinRadius    smallest crater radius (blocks)
 * @param craterMaxRadius    largest crater radius (blocks); depth is radius / 4
 * @param caves              whether caverns and tunnels are carved
 * @param lavaLevel          caves at or below this height fill with lava
 * @param ores               ore layers
 */
public record TerrainSettings(
        int baseHeight,
        int highlandRise,
        int mariaHills,
        int highlandHills,
        boolean craters,
        int craterCellSize,
        double craterChance,
        double craterMinRadius,
        double craterMaxRadius,
        boolean caves,
        int lavaLevel,
        List<OreSpec> ores) {

    public TerrainSettings {
        ores = List.copyOf(ores);
    }

    public static TerrainSettings defaults() {
        return new TerrainSettings(
                70, 22, 6, 20,
                true, 48, 0.6, 5, 80,
                true, -54,
                OreSpec.defaults());
    }
}
