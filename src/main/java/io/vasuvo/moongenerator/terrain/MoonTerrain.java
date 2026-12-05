package io.vasuvo.moongenerator.terrain;

import org.bukkit.util.noise.SimplexOctaveGenerator;

import java.util.List;
import java.util.SplittableRandom;

/**
 * The moon terrain for one world seed. Immutable and thread-safe: chunks can be generated in
 * parallel and in any order.
 *
 * <p>Layers of a column, from the top down:
 * <ol>
 *   <li><b>Regolith</b> (2-3 blocks): concrete powder. Dark grey in the lowland maria, light grey
 *       in the highlands, bright white flecks on fresh crater ejecta. Crater bowls have no regolith
 *       and show bare andesite, stone and tuff instead.</li>
 *   <li><b>Subsoil</b> (3 blocks): smooth basalt under the maria, andesite under the highlands.</li>
 *   <li><b>Bedrock layer</b>: stone, turning into deepslate between y=8 and y=0 (dithered like
 *       vanilla), with a dithered bedrock floor. Ore veins replace stone and deepslate only, so they
 *       always sit in a vanilla-looking background.</li>
 * </ol>
 * Caverns and winding tunnels are carved out of the stone and deepslate, never closer than
 * {@link #CAVE_ROOF} blocks to the surface (so the falling concrete powder is always supported).
 * Caves at or below the lava level fill with lava.
 */
public final class MoonTerrain {
    /** Minimum regolith thickness; one more block on about half the columns. */
    static final int REGOLITH_DEPTH = 2;
    static final int SUBSOIL_DEPTH = 3;
    /** Solid blocks always kept between the surface and any cave. */
    static final int CAVE_ROOF = 8;
    /** Stone above this height, deepslate below {@link #DEEPSLATE_BOTTOM}, dithered between. */
    static final int DEEPSLATE_TOP = 8;
    static final int DEEPSLATE_BOTTOM = 0;
    /** Bedrock floor thickness (the bottom layer is always bedrock, the rest dithered). */
    static final int BEDROCK_LAYERS = 5;
    /** Crater-bowl strength above which the regolith is stripped off. */
    static final double BARE_ROCK_BOWL = 0.15;

    /** Caves are sampled every CAVE_CELL blocks and interpolated in between. */
    private static final int CAVE_CELL = 4;
    /** Caverns are stretched horizontally: y is multiplied by this before sampling. */
    private static final double CAVERN_SQUASH = 1.8;
    /** Half-width of the noise band that forms tunnels (bigger = wider, more tunnels). */
    private static final double TUNNEL_WIDTH = 0.07;
    /** Cavern threshold at the bottom of the world and how much it rises towards the surface. */
    private static final double CAVERN_THRESHOLD_DEEP = 0.40;
    private static final double CAVERN_THRESHOLD_RISE = 0.22;

    private static final long SALT_REGOLITH = 0x5245474F4C495448L;
    private static final long SALT_ROCK = 0x524F434B524F434BL;
    private static final long SALT_ORES = 0x4F52455645494E53L;

    private final long seed;
    private final TerrainSettings settings;
    private final CraterField craterField; // null when craters are off
    private final SimplexOctaveGenerator highlandNoise;
    private final SimplexOctaveGenerator hillNoise;
    private final SimplexOctaveGenerator detailNoise;
    private final SimplexOctaveGenerator patchNoise;
    private final SimplexOctaveGenerator cavernNoise;
    private final SimplexOctaveGenerator tunnelNoiseA;
    private final SimplexOctaveGenerator tunnelNoiseB;

    public MoonTerrain(long seed, TerrainSettings settings) {
        this.seed = seed;
        this.settings = settings;
        this.craterField = settings.craters()
                ? new CraterField(seed, settings.craterCellSize(), settings.craterChance(),
                        settings.craterMinRadius(), settings.craterMaxRadius())
                : null;
        this.highlandNoise = noise(1, 3, 1.0 / 700);
        this.hillNoise = noise(2, 4, 1.0 / 150);
        this.detailNoise = noise(3, 2, 1.0 / 20);
        this.patchNoise = noise(4, 2, 1.0 / 9);
        this.cavernNoise = noise(5, 2, 1.0 / 64);
        this.tunnelNoiseA = noise(6, 2, 1.0 / 56);
        this.tunnelNoiseB = noise(7, 2, 1.0 / 56);
    }

    private SimplexOctaveGenerator noise(int index, int octaves, double scale) {
        SimplexOctaveGenerator generator = new SimplexOctaveGenerator(Hash.mix(seed + index), octaves);
        generator.setScale(scale);
        return generator;
    }

    public TerrainSettings settings() {
        return settings;
    }

    /** Height of the top solid block at block column (x, z), ignoring caves. */
    public int surfaceHeight(int x, int z, int minY, int maxY) {
        List<CraterField.Crater> craters = craterField == null ? List.of() : craterField.cratersNear(x, z, x, z);
        return column(x, z, craters, minY, maxY).surface();
    }

    /** Generates one chunk. {@code maxY} is exclusive, as in Bukkit's ChunkData. */
    public ChunkBuffer generateChunk(int chunkX, int chunkZ, int minY, int maxY) {
        ChunkBuffer buffer = new ChunkBuffer(minY, maxY);
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        List<CraterField.Crater> craters = craterField == null
                ? List.of()
                : craterField.cratersNear(baseX, baseZ, baseX + 15, baseZ + 15);

        Column[] columns = new Column[256];
        int highestSurface = minY;
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                Column column = column(baseX + x, baseZ + z, craters, minY, maxY);
                columns[z << 4 | x] = column;
                highestSurface = Math.max(highestSurface, column.surface());
            }
        }

        CaveGrid caves = settings.caves() ? new CaveGrid(baseX, baseZ, minY, highestSurface) : null;
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                fillColumn(buffer, x, z, baseX + x, baseZ + z, columns[z << 4 | x], caves);
            }
        }
        placeOres(buffer, chunkX, chunkZ);
        return buffer;
    }

    // --- Surface shape ----------------------------------------------------------------------

    /**
     * Shape of one column.
     *
     * @param surface  top solid block
     * @param highland 0 (maria) .. 1 (highlands)
     * @param crater   crater influence
     */
    record Column(int surface, double highland, CraterField.Sample crater) {
    }

    private Column column(int x, int z, List<CraterField.Crater> craters, int minY, int maxY) {
        double highland = smoothstep(-0.2, 0.25, highlandNoise.noise(x, z, 2, 0.5, true));
        double hills = hillNoise.noise(x, z, 2, 0.5, true);
        double detail = detailNoise.noise(x, z, 2, 0.5, true);
        CraterField.Sample crater = CraterField.sample(craters, x, z);

        double hillAmplitude = settings.mariaHills() + highland * (settings.highlandHills() - settings.mariaHills());
        double height = settings.baseHeight()
                + highland * settings.highlandRise()
                + hills * hillAmplitude
                + detail * 1.5
                + crater.offset();
        int surface = (int) Math.round(height);
        surface = Math.clamp(surface, minY + BEDROCK_LAYERS + CAVE_ROOF + 2, maxY - 2);
        return new Column(surface, highland, crater);
    }

    // --- Column fill ------------------------------------------------------------------------

    private void fillColumn(ChunkBuffer buffer, int localX, int localZ, int x, int z, Column column, CaveGrid caves) {
        int surface = column.surface();
        long columnHash = Hash.hash(seed ^ SALT_REGOLITH, x, z);
        boolean bareRock = column.crater().bowl() > BARE_ROCK_BOWL;
        int regolithBottom = surface - (REGOLITH_DEPTH + (int) (columnHash & 1)) + 1;
        int subsoilBottom = regolithBottom - SUBSOIL_DEPTH;
        int caveCeiling = surface - CAVE_ROOF;

        for (int y = surface; y >= buffer.minY(); y--) {
            MoonBlock block;
            if (y >= regolithBottom) {
                block = bareRock ? bareRock(x, y, z) : regolith(x, y, z, column);
            } else if (y >= subsoilBottom) {
                block = bareRock ? bareRock(x, y, z) : subsoil(x, y, z, column);
            } else {
                block = rock(x, y, z, buffer.minY());
                if (caves != null && block != MoonBlock.BEDROCK && y <= caveCeiling
                        && caves.isCave(localX, y, localZ)) {
                    block = y <= settings.lavaLevel() ? MoonBlock.LAVA : MoonBlock.CAVE_AIR;
                }
            }
            buffer.set(localX, y, localZ, block);
        }
    }

    /** Top layer: the moon dust. */
    private MoonBlock regolith(int x, int y, int z, Column column) {
        double roll = Hash.unit(Hash.hash(seed ^ SALT_REGOLITH, x, y, z));
        double ejecta = column.crater().ejecta();
        if (ejecta > 0 && roll < ejecta * 0.5) {
            // Fresh ejecta around craters: brighter than the ground around it.
            double pick = roll / (ejecta * 0.5);
            return pick < 0.70 ? MoonBlock.LIGHT_GRAY_CONCRETE_POWDER
                    : pick < 0.92 ? MoonBlock.WHITE_CONCRETE_POWDER
                    : MoonBlock.CALCITE;
        }
        boolean patch = patchNoise.noise(x, z, 2, 0.5, true) > 0.55;
        if (isHighland(x, z, column)) {
            if (roll < 0.06) {
                return MoonBlock.CALCITE;
            }
            return patch ? MoonBlock.ANDESITE : MoonBlock.LIGHT_GRAY_CONCRETE_POWDER;
        }
        if (roll < 0.08) {
            return MoonBlock.TUFF;
        }
        return patch ? MoonBlock.LIGHT_GRAY_CONCRETE_POWDER : MoonBlock.GRAY_CONCRETE_POWDER;
    }

    /** Layer under the regolith: basalt under the maria (old lava plains), andesite under the highlands. */
    private MoonBlock subsoil(int x, int y, int z, Column column) {
        return isHighland(x, z, column) ? MoonBlock.ANDESITE : MoonBlock.SMOOTH_BASALT;
    }

    /** Ragged maria/highland border: the threshold wobbles per block. */
    private boolean isHighland(int x, int z, Column column) {
        double jitter = (Hash.unit(Hash.hash(seed ^ SALT_ROCK, x, z)) - 0.5) * 0.2;
        return column.highland() + jitter > 0.5;
    }

    /**
     * Exposed rock on crater floors. Deliberately not plain stone, so ore veins (which replace
     * stone) never show up in the surface layers.
     */
    private MoonBlock bareRock(int x, int y, int z) {
        double roll = Hash.unit(Hash.hash(seed ^ SALT_ROCK, x, y, z));
        return roll < 0.65 ? MoonBlock.ANDESITE : MoonBlock.TUFF;
    }

    /** Deep rock: bedrock floor, deepslate, stone. */
    private MoonBlock rock(int x, int y, int z, int minY) {
        if (y == minY) {
            return MoonBlock.BEDROCK;
        }
        if (y < minY + BEDROCK_LAYERS) {
            double chance = (double) (minY + BEDROCK_LAYERS - y) / BEDROCK_LAYERS;
            if (Hash.unit(Hash.hash(seed ^ SALT_ROCK ^ 1, x, y, z)) < chance) {
                return MoonBlock.BEDROCK;
            }
        }
        if (y < DEEPSLATE_BOTTOM) {
            return MoonBlock.DEEPSLATE;
        }
        if (y < DEEPSLATE_TOP) {
            double chance = (double) (DEEPSLATE_TOP - y) / (DEEPSLATE_TOP - DEEPSLATE_BOTTOM);
            if (Hash.unit(Hash.hash(seed ^ SALT_ROCK ^ 2, x, y, z)) < chance) {
                return MoonBlock.DEEPSLATE;
            }
        }
        return MoonBlock.STONE;
    }

    // --- Caves ------------------------------------------------------------------------------

    /**
     * Cave noise for one chunk, sampled on a coarse grid (every {@link #CAVE_CELL} blocks) and
     * trilinearly interpolated, which is far cheaper than sampling 3D noise per block.
     */
    private final class CaveGrid {
        private static final int SIZE_XZ = 16 / CAVE_CELL + 1;
        private final int minY;
        private final int sizeY;
        private final double[] cavern;
        private final double[] tunnelA;
        private final double[] tunnelB;

        CaveGrid(int baseX, int baseZ, int minY, int topY) {
            this.minY = minY;
            this.sizeY = (topY - minY) / CAVE_CELL + 2;
            int points = SIZE_XZ * SIZE_XZ * sizeY;
            cavern = new double[points];
            tunnelA = new double[points];
            tunnelB = new double[points];
            for (int iy = 0; iy < sizeY; iy++) {
                int y = minY + iy * CAVE_CELL;
                for (int iz = 0; iz < SIZE_XZ; iz++) {
                    int z = baseZ + iz * CAVE_CELL;
                    for (int ix = 0; ix < SIZE_XZ; ix++) {
                        int x = baseX + ix * CAVE_CELL;
                        int i = index(ix, iy, iz);
                        cavern[i] = cavernNoise.noise(x, y * CAVERN_SQUASH, z, 2, 0.5, true);
                        tunnelA[i] = tunnelNoiseA.noise(x, y * 1.3, z, 2, 0.5, true);
                        tunnelB[i] = tunnelNoiseB.noise(x, y * 1.3, z, 2, 0.5, true);
                    }
                }
            }
        }

        boolean isCave(int localX, int y, int localZ) {
            double fx = (double) localX / CAVE_CELL;
            double fy = (double) (y - minY) / CAVE_CELL;
            double fz = (double) localZ / CAVE_CELL;
            double depth = Math.clamp((y - minY) / 240.0, 0.0, 1.0);
            double threshold = CAVERN_THRESHOLD_DEEP + CAVERN_THRESHOLD_RISE * depth;
            if (sample(cavern, fx, fy, fz) > threshold) {
                return true;
            }
            return Math.abs(sample(tunnelA, fx, fy, fz)) < TUNNEL_WIDTH
                    && Math.abs(sample(tunnelB, fx, fy, fz)) < TUNNEL_WIDTH;
        }

        private double sample(double[] grid, double fx, double fy, double fz) {
            int x0 = Math.min((int) fx, SIZE_XZ - 2);
            int y0 = Math.min((int) fy, sizeY - 2);
            int z0 = Math.min((int) fz, SIZE_XZ - 2);
            double tx = fx - x0;
            double ty = fy - y0;
            double tz = fz - z0;
            double c000 = grid[index(x0, y0, z0)];
            double c100 = grid[index(x0 + 1, y0, z0)];
            double c010 = grid[index(x0, y0 + 1, z0)];
            double c110 = grid[index(x0 + 1, y0 + 1, z0)];
            double c001 = grid[index(x0, y0, z0 + 1)];
            double c101 = grid[index(x0 + 1, y0, z0 + 1)];
            double c011 = grid[index(x0, y0 + 1, z0 + 1)];
            double c111 = grid[index(x0 + 1, y0 + 1, z0 + 1)];
            double c00 = lerp(tx, c000, c100);
            double c10 = lerp(tx, c010, c110);
            double c01 = lerp(tx, c001, c101);
            double c11 = lerp(tx, c011, c111);
            return lerp(tz, lerp(ty, c00, c10), lerp(ty, c01, c11));
        }

        private int index(int ix, int iy, int iz) {
            return (iy * SIZE_XZ + iz) * SIZE_XZ + ix;
        }
    }

    // --- Ores -------------------------------------------------------------------------------

    /**
     * Places ore veins. Veins are seeded per chunk, and each chunk also replays the veins of its
     * eight neighbours, so veins that straddle a chunk border are complete on both sides.
     */
    private void placeOres(ChunkBuffer buffer, int chunkX, int chunkZ) {
        List<OreSpec> ores = settings.ores();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int sourceX = chunkX + dx;
                int sourceZ = chunkZ + dz;
                for (int i = 0; i < ores.size(); i++) {
                    OreSpec spec = ores.get(i);
                    SplittableRandom random = new SplittableRandom(Hash.hash(seed ^ SALT_ORES ^ Hash.mix(i), sourceX, sourceZ));
                    for (int vein = 0; vein < spec.veinsPerChunk(); vein++) {
                        int x = (sourceX << 4) + random.nextInt(16);
                        int z = (sourceZ << 4) + random.nextInt(16);
                        int y = veinHeight(spec, random);
                        placeVein(buffer, chunkX, chunkZ, spec, x, y, z, random);
                    }
                }
            }
        }
    }

    private static int veinHeight(OreSpec spec, SplittableRandom random) {
        int range = spec.maxY() - spec.minY() + 1;
        return switch (spec.distribution()) {
            case UNIFORM -> spec.minY() + random.nextInt(range);
            case TRIANGLE -> spec.minY() + (random.nextInt(range) + random.nextInt(range)) / 2;
        };
    }

    /** A blob of {@code veinSize} blocks scattered around the centre (consumes the same random numbers whether or not it lands in this chunk). */
    private static void placeVein(ChunkBuffer buffer, int chunkX, int chunkZ, OreSpec spec,
                                  int centreX, int centreY, int centreZ, SplittableRandom random) {
        double spread = 0.5 + Math.cbrt(spec.veinSize()) * 0.45;
        for (int n = 0; n < spec.veinSize(); n++) {
            int x = centreX + (int) Math.round(random.nextGaussian() * spread);
            int y = centreY + (int) Math.round(random.nextGaussian() * spread);
            int z = centreZ + (int) Math.round(random.nextGaussian() * spread);
            if ((x >> 4) != chunkX || (z >> 4) != chunkZ || !buffer.inRange(y)) {
                continue;
            }
            int localX = x & 15;
            int localZ = z & 15;
            MoonBlock current = buffer.get(localX, y, localZ);
            if (current == MoonBlock.STONE) {
                buffer.set(localX, y, localZ, spec.ore().inStone);
            } else if (current == MoonBlock.DEEPSLATE) {
                buffer.set(localX, y, localZ, spec.ore().inDeepslate);
            }
        }
    }

    // --- Maths ------------------------------------------------------------------------------

    static double lerp(double t, double a, double b) {
        return a + (b - a) * t;
    }

    static double smoothstep(double edge0, double edge1, double value) {
        double t = Math.clamp((value - edge0) / (edge1 - edge0), 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }
}
