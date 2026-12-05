package io.vasuvo.moongenerator.terrain;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Where the craters are, and how they shape the ground.
 *
 * <p>The world is divided into square cells of {@code cellSize} blocks. Each cell holds at most one
 * crater, decided purely from the seed and the cell's coordinates, so any chunk can work out every
 * crater that reaches it without stored state. (Upstream moon-generator saved pending craters to
 * YAML and painted them into neighbouring chunks later, which its author noted could cause
 * run-away generation.)
 *
 * <p>The profile is upstream's "parabolic crater": a bowl {@code d²/(3D) - D} cut off by a
 * cone {@code D - d/4}, where {@code D} is the depth and the outer radius is {@code 4D}. The bowl
 * reaches {@code -D} at the centre, the raised rim peaks at roughly {@code 0.47 D} about halfway out,
 * and the outer apron slopes back to 0 at the radius.
 */
public final class CraterField {
    /** Outer radius divided by depth (upstream used radius = depth * 4). */
    public static final double RADIUS_TO_DEPTH = 4.0;
    /** Rim distance as a multiple of depth, where the bowl and cone meet: 1.5 * (sqrt(1/16 + 8/3) - 1/4). */
    static final double RIM_TO_DEPTH = 1.5 * (Math.sqrt(1.0 / 16.0 + 8.0 / 3.0) - 0.25);
    /** Skews radii towards the small end so big craters stay rare. */
    private static final double SIZE_SKEW = 2.8;
    private static final long SALT = 0x6372617465727321L; // "craters!"

    /** One crater: centre in block coordinates, outer radius and depth in blocks. */
    public record Crater(int x, int z, double radius, double depth) {
        /** Distance from the centre to the top of the rim. */
        public double rimDistance() {
            return depth * RIM_TO_DEPTH;
        }

        /** Height change at horizontal distance {@code d} from the centre (0 outside the radius). */
        public double offsetAt(double d) {
            if (d >= radius) {
                return 0;
            }
            double bowl = d * d / (3.0 * depth) - depth;
            double cone = depth - d / RADIUS_TO_DEPTH;
            return Math.min(bowl, cone);
        }
    }

    /**
     * Combined effect of all craters on one column.
     *
     * @param offset height change in blocks (negative in bowls, positive on rims)
     * @param bowl   0..1, how deep inside a bowl the column is (1 at a centre); drives exposed-rock floors
     * @param ejecta 0..1, how close to a crater the column is (1 at a centre, 0 at the outer radius);
     *               drives bright ejecta on rims and aprons
     */
    public record Sample(double offset, double bowl, double ejecta) {
        public static final Sample NONE = new Sample(0, 0, 0);
    }

    private final long seed;
    private final int cellSize;
    private final double chance;
    private final double minRadius;
    private final double maxRadius;

    public CraterField(long seed, int cellSize, double chance, double minRadius, double maxRadius) {
        if (cellSize < 16) {
            throw new IllegalArgumentException("cellSize must be at least 16, got " + cellSize);
        }
        if (minRadius <= 0 || maxRadius < minRadius) {
            throw new IllegalArgumentException("need 0 < minRadius <= maxRadius, got " + minRadius + ".." + maxRadius);
        }
        this.seed = seed ^ SALT;
        this.cellSize = cellSize;
        this.chance = chance;
        this.minRadius = minRadius;
        this.maxRadius = maxRadius;
    }

    /** The crater in cell ({@code cellX}, {@code cellZ}), or null if that cell has none. */
    public Crater craterInCell(int cellX, int cellZ) {
        long h = Hash.hash(seed, cellX, cellZ);
        if (Hash.unit(h) >= chance) {
            return null;
        }
        SplittableRandom random = new SplittableRandom(Hash.mix(h));
        int x = cellX * cellSize + random.nextInt(cellSize);
        int z = cellZ * cellSize + random.nextInt(cellSize);
        double radius = minRadius + (maxRadius - minRadius) * Math.pow(random.nextDouble(), SIZE_SKEW);
        return new Crater(x, z, radius, radius / RADIUS_TO_DEPTH);
    }

    /** Every crater whose radius reaches into the block rectangle [minX..maxX] x [minZ..maxZ]. */
    public List<Crater> cratersNear(int minX, int minZ, int maxX, int maxZ) {
        int reach = (int) Math.ceil(maxRadius);
        int minCellX = Math.floorDiv(minX - reach, cellSize);
        int maxCellX = Math.floorDiv(maxX + reach, cellSize);
        int minCellZ = Math.floorDiv(minZ - reach, cellSize);
        int maxCellZ = Math.floorDiv(maxZ + reach, cellSize);
        List<Crater> result = new ArrayList<>();
        for (int cx = minCellX; cx <= maxCellX; cx++) {
            for (int cz = minCellZ; cz <= maxCellZ; cz++) {
                Crater crater = craterInCell(cx, cz);
                if (crater != null && reaches(crater, minX, minZ, maxX, maxZ)) {
                    result.add(crater);
                }
            }
        }
        return result;
    }

    /** Combined crater effect at block column ({@code x}, {@code z}) from the given craters. */
    public static Sample sample(List<Crater> craters, int x, int z) {
        double offset = 0;
        double bowl = 0;
        double ejecta = 0;
        for (Crater crater : craters) {
            double d = Math.hypot(x - crater.x(), z - crater.z());
            if (d >= crater.radius()) {
                continue;
            }
            offset += crater.offsetAt(d);
            bowl = Math.max(bowl, 1.0 - d / crater.rimDistance());
            ejecta = Math.max(ejecta, 1.0 - d / crater.radius());
        }
        return offset == 0 && ejecta == 0 ? Sample.NONE : new Sample(offset, bowl, ejecta);
    }

    private static boolean reaches(Crater c, int minX, int minZ, int maxX, int maxZ) {
        double dx = Math.max(0, Math.max(minX - c.x(), c.x() - maxX));
        double dz = Math.max(0, Math.max(minZ - c.z(), c.z() - maxZ));
        return dx * dx + dz * dz < c.radius() * c.radius();
    }
}
