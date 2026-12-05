package io.vasuvo.moongenerator.terrain;

/**
 * The blocks of one chunk (16 x height x 16) while it is being generated. Unset blocks are
 * {@link MoonBlock#AIR}. Coordinates are chunk-local x/z (0..15) and absolute y.
 */
public final class ChunkBuffer {
    private final int minY;
    private final int maxY; // exclusive
    private final MoonBlock[] blocks;

    public ChunkBuffer(int minY, int maxY) {
        if (maxY <= minY) {
            throw new IllegalArgumentException("maxY must be above minY");
        }
        this.minY = minY;
        this.maxY = maxY;
        this.blocks = new MoonBlock[16 * 16 * (maxY - minY)];
    }

    public int minY() {
        return minY;
    }

    /** Exclusive top. */
    public int maxY() {
        return maxY;
    }

    public boolean inRange(int y) {
        return y >= minY && y < maxY;
    }

    public MoonBlock get(int x, int y, int z) {
        MoonBlock block = blocks[index(x, y, z)];
        return block == null ? MoonBlock.AIR : block;
    }

    public void set(int x, int y, int z, MoonBlock block) {
        blocks[index(x, y, z)] = block;
    }

    private int index(int x, int y, int z) {
        if ((x & ~15) != 0 || (z & ~15) != 0 || !inRange(y)) {
            throw new IndexOutOfBoundsException("(" + x + ", " + y + ", " + z + ") is outside the chunk");
        }
        return ((y - minY) << 8) | (z << 4) | x;
    }
}
