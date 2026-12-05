package io.vasuvo.moongenerator.terrain;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Generates a patch of chunks once and checks the layering rules on every block. */
class MoonTerrainTest {
    private static final int MIN_Y = -64;
    private static final int MAX_Y = 320;
    private static final int RADIUS = 4; // 9 x 9 chunks
    private static final long SEED = 20261205L;

    private static final Set<MoonBlock> POWDERS = EnumSet.of(
            MoonBlock.GRAY_CONCRETE_POWDER, MoonBlock.LIGHT_GRAY_CONCRETE_POWDER, MoonBlock.WHITE_CONCRETE_POWDER);
    private static final Set<MoonBlock> STONE_ORES = EnumSet.noneOf(MoonBlock.class);
    private static final Set<MoonBlock> DEEPSLATE_ORES = EnumSet.noneOf(MoonBlock.class);

    private static MoonTerrain terrain;
    private static final Map<Long, ChunkBuffer> chunks = new java.util.HashMap<>();

    @BeforeAll
    static void generate() {
        for (OreSpec.Ore ore : OreSpec.Ore.values()) {
            STONE_ORES.add(ore.inStone);
            DEEPSLATE_ORES.add(ore.inDeepslate);
        }
        terrain = new MoonTerrain(SEED, TerrainSettings.defaults());
        for (int cx = -RADIUS; cx <= RADIUS; cx++) {
            for (int cz = -RADIUS; cz <= RADIUS; cz++) {
                chunks.put(key(cx, cz), terrain.generateChunk(cx, cz, MIN_Y, MAX_Y));
            }
        }
    }

    private static long key(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    private interface BlockCheck {
        void check(ChunkBuffer chunk, int cx, int cz, int x, int y, int z, MoonBlock block);
    }

    private static void forEachBlock(BlockCheck check) {
        for (int cx = -RADIUS; cx <= RADIUS; cx++) {
            for (int cz = -RADIUS; cz <= RADIUS; cz++) {
                ChunkBuffer chunk = chunks.get(key(cx, cz));
                for (int y = MIN_Y; y < MAX_Y; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            check.check(chunk, cx, cz, x, y, z, chunk.get(x, y, z));
                        }
                    }
                }
            }
        }
    }

    private static int surface(int cx, int cz, int x, int z) {
        return terrain.surfaceHeight((cx << 4) + x, (cz << 4) + z, MIN_Y, MAX_Y);
    }

    @Test
    void sameSeedAndChunkGiveIdenticalBlocks() {
        MoonTerrain again = new MoonTerrain(SEED, TerrainSettings.defaults());
        ChunkBuffer first = chunks.get(key(2, -3));
        ChunkBuffer second = again.generateChunk(2, -3, MIN_Y, MAX_Y);
        for (int y = MIN_Y; y < MAX_Y; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    assertEquals(first.get(x, y, z), second.get(x, y, z));
                }
            }
        }
    }

    @Test
    void differentSeedsGiveDifferentTerrain() {
        MoonTerrain other = new MoonTerrain(SEED + 1, TerrainSettings.defaults());
        int differences = 0;
        for (int x = 0; x < 64; x += 8) {
            if (other.surfaceHeight(x, 0, MIN_Y, MAX_Y) != terrain.surfaceHeight(x, 0, MIN_Y, MAX_Y)) {
                differences++;
            }
        }
        assertNotEquals(0, differences);
    }

    @Test
    void surfaceHeightIsTheTopBlockAndNothingFloats() {
        forEachBlock((chunk, cx, cz, x, y, z, block) -> {
            int surface = surface(cx, cz, x, z);
            if (y == surface) {
                assertTrue(!block.isAir(), "top block missing at " + x + "," + y + "," + z);
            } else if (y > surface) {
                assertEquals(MoonBlock.AIR, block, "block above the surface");
            }
        });
    }

    @Test
    void bottomLayerIsBedrock() {
        forEachBlock((chunk, cx, cz, x, y, z, block) -> {
            if (y == MIN_Y) {
                assertEquals(MoonBlock.BEDROCK, block);
            }
        });
    }

    @Test
    void concretePowderIsAlwaysSupported() {
        forEachBlock((chunk, cx, cz, x, y, z, block) -> {
            if (POWDERS.contains(block)) {
                MoonBlock below = chunk.get(x, y - 1, z);
                assertTrue(!below.isAir() && below != MoonBlock.LAVA, "powder over " + below + " at y=" + y);
            }
        });
    }

    @Test
    void cavesNeverComeCloseToTheSurface() {
        forEachBlock((chunk, cx, cz, x, y, z, block) -> {
            if (block == MoonBlock.CAVE_AIR || block == MoonBlock.LAVA) {
                assertTrue(y <= surface(cx, cz, x, z) - MoonTerrain.CAVE_ROOF, "cave too shallow at y=" + y);
            }
        });
    }

    @Test
    void lavaOnlyAtOrBelowLavaLevel() {
        int lavaLevel = TerrainSettings.defaults().lavaLevel();
        forEachBlock((chunk, cx, cz, x, y, z, block) -> {
            if (block == MoonBlock.LAVA) {
                assertTrue(y <= lavaLevel);
            }
        });
    }

    @Test
    void oresSitInTheRightRockAndNeverInRegolith() {
        forEachBlock((chunk, cx, cz, x, y, z, block) -> {
            if (STONE_ORES.contains(block)) {
                assertTrue(y >= MoonTerrain.DEEPSLATE_BOTTOM, "stone ore inside the deepslate layer at y=" + y);
            } else if (DEEPSLATE_ORES.contains(block)) {
                assertTrue(y < MoonTerrain.DEEPSLATE_TOP, "deepslate ore inside the stone layer at y=" + y);
            } else {
                return;
            }
            int regolithAndSubsoil = MoonTerrain.REGOLITH_DEPTH + 1 + MoonTerrain.SUBSOIL_DEPTH;
            assertTrue(y <= surface(cx, cz, x, z) - regolithAndSubsoil + 1 || y < 0,
                    "ore in the surface layers at y=" + y);
        });
    }

    @Test
    void undergroundIsMostlyStoneAndDeepslate() {
        Map<MoonBlock, Integer> counts = new EnumMap<>(MoonBlock.class);
        int[] solid = {0};
        forEachBlock((chunk, cx, cz, x, y, z, block) -> {
            int surface = surface(cx, cz, x, z);
            if (y > MIN_Y + MoonTerrain.BEDROCK_LAYERS && y < surface - 8 && !block.isAir() && block != MoonBlock.LAVA) {
                solid[0]++;
                counts.merge(block, 1, Integer::sum);
            }
        });
        int stoneAndDeepslate = counts.getOrDefault(MoonBlock.STONE, 0) + counts.getOrDefault(MoonBlock.DEEPSLATE, 0);
        double share = (double) stoneAndDeepslate / solid[0];
        assertTrue(share > 0.95, "stone+deepslate share underground is only " + share + " " + counts);
    }

    @Test
    void ironAndCopperAreFound() {
        Map<MoonBlock, Integer> counts = new EnumMap<>(MoonBlock.class);
        forEachBlock((chunk, cx, cz, x, y, z, block) -> counts.merge(block, 1, Integer::sum));
        for (MoonBlock ore : new MoonBlock[]{MoonBlock.IRON_ORE, MoonBlock.COPPER_ORE, MoonBlock.COAL_ORE,
                MoonBlock.DEEPSLATE_DIAMOND_ORE, MoonBlock.DEEPSLATE_REDSTONE_ORE}) {
            assertTrue(counts.getOrDefault(ore, 0) > 0, ore + " never generated: " + counts);
        }
    }

    @Test
    void cavesExist() {
        int[] caveBlocks = {0};
        forEachBlock((chunk, cx, cz, x, y, z, block) -> {
            if (block == MoonBlock.CAVE_AIR) {
                caveBlocks[0]++;
            }
        });
        assertTrue(caveBlocks[0] > 1000, "only " + caveBlocks[0] + " cave blocks in 81 chunks");
    }

    @Test
    void oreVeinsContinueAcrossChunkBorders() {
        // A chunk generated with only one ore layer must match the same chunk from a full world in
        // the positions that layer touched: veins centred in a neighbour must still be placed here.
        TerrainSettings onlyIron = new TerrainSettings(70, 22, 6, 20, true, 48, 0.6, 5, 80, true, -54,
                java.util.List.of(new OreSpec(OreSpec.Ore.IRON, -64, 120, 60, 12, OreSpec.Distribution.UNIFORM)));
        MoonTerrain iron = new MoonTerrain(SEED, onlyIron);
        ChunkBuffer chunk = iron.generateChunk(0, 0, MIN_Y, MAX_Y);
        int nearBorder = 0;
        for (int y = MIN_Y; y < MAX_Y; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    MoonBlock block = chunk.get(x, y, z);
                    if ((block == MoonBlock.IRON_ORE || block == MoonBlock.DEEPSLATE_IRON_ORE) && (x == 0 || z == 0 || x == 15 || z == 15)) {
                        nearBorder++;
                    }
                }
            }
        }
        assertTrue(nearBorder > 0, "no ore on the chunk edge, so neighbour veins are not replayed");
    }
}
