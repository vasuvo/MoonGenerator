package io.vasuvo.moongenerator.terrain;

import java.util.List;

/**
 * One ore layer: which ore, at which heights, how many veins per chunk and how big.
 *
 * <p>Veins only replace {@link MoonBlock#STONE} (with the stone ore) and {@link MoonBlock#DEEPSLATE}
 * (with the deepslate ore), so ores always sit in a stone or deepslate background, never in the
 * surface regolith.
 *
 * @param ore          which ore
 * @param minY         lowest vein-centre height
 * @param maxY         highest vein-centre height
 * @param veinsPerChunk veins attempted per chunk (veins in solid rock only; ones in air or regolith place less)
 * @param veinSize     blocks per vein (before overlaps)
 * @param distribution how vein heights are spread between minY and maxY
 */
public record OreSpec(Ore ore, int minY, int maxY, int veinsPerChunk, int veinSize, Distribution distribution) {

    /** Ores, each with its stone and deepslate block. */
    public enum Ore {
        COAL(MoonBlock.COAL_ORE, MoonBlock.DEEPSLATE_COAL_ORE),
        IRON(MoonBlock.IRON_ORE, MoonBlock.DEEPSLATE_IRON_ORE),
        COPPER(MoonBlock.COPPER_ORE, MoonBlock.DEEPSLATE_COPPER_ORE),
        GOLD(MoonBlock.GOLD_ORE, MoonBlock.DEEPSLATE_GOLD_ORE),
        REDSTONE(MoonBlock.REDSTONE_ORE, MoonBlock.DEEPSLATE_REDSTONE_ORE),
        LAPIS(MoonBlock.LAPIS_ORE, MoonBlock.DEEPSLATE_LAPIS_ORE),
        DIAMOND(MoonBlock.DIAMOND_ORE, MoonBlock.DEEPSLATE_DIAMOND_ORE),
        EMERALD(MoonBlock.EMERALD_ORE, MoonBlock.DEEPSLATE_EMERALD_ORE);

        public final MoonBlock inStone;
        public final MoonBlock inDeepslate;

        Ore(MoonBlock inStone, MoonBlock inDeepslate) {
            this.inStone = inStone;
            this.inDeepslate = inDeepslate;
        }
    }

    /** UNIFORM: any height equally likely. TRIANGLE: most likely halfway between minY and maxY. */
    public enum Distribution { UNIFORM, TRIANGLE }

    public OreSpec {
        if (maxY < minY) {
            throw new IllegalArgumentException(ore + ": maxY " + maxY + " is below minY " + minY);
        }
        if (veinsPerChunk < 0 || veinSize < 1) {
            throw new IllegalArgumentException(ore + ": veins must be >= 0 and size >= 1");
        }
    }

    /**
     * Defaults close to vanilla's ore placement (1.18+ heights, slightly simplified). Diamond,
     * redstone and gold sit deep in deepslate; iron and copper are common in the stone layer.
     */
    public static List<OreSpec> defaults() {
        return List.of(
                new OreSpec(Ore.COAL, 0, 160, 18, 14, Distribution.UNIFORM),
                new OreSpec(Ore.IRON, -24, 56, 10, 9, Distribution.TRIANGLE),
                new OreSpec(Ore.IRON, -64, 72, 10, 4, Distribution.UNIFORM),
                new OreSpec(Ore.COPPER, -16, 112, 16, 10, Distribution.TRIANGLE),
                new OreSpec(Ore.GOLD, -64, 32, 4, 9, Distribution.TRIANGLE),
                new OreSpec(Ore.REDSTONE, -64, 15, 4, 8, Distribution.UNIFORM),
                new OreSpec(Ore.LAPIS, -64, 64, 3, 7, Distribution.TRIANGLE),
                new OreSpec(Ore.DIAMOND, -64, 16, 5, 4, Distribution.UNIFORM));
    }
}
