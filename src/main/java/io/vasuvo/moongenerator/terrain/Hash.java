package io.vasuvo.moongenerator.terrain;

/**
 * Stateless integer hashing (SplitMix64 finaliser).
 *
 * <p>The generator never keeps a shared {@code Random}: every random choice is a pure function of
 * the world seed and block or cell coordinates. That makes chunks identical no matter which order
 * or thread they are generated on, and lets features that cross chunk borders (craters, ore veins)
 * be recomputed by each chunk they touch instead of being stored.
 */
public final class Hash {
    private Hash() {
    }

    /** SplitMix64 finaliser: a well-mixed 64-bit permutation. */
    public static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    public static long hash(long seed, int a, int b) {
        return mix(seed ^ mix(a * 0x9E3779B97F4A7C15L ^ mix(b + 0x632BE59BD9B4E019L)));
    }

    public static long hash(long seed, int a, int b, int c) {
        return mix(hash(seed, a, b) ^ mix(c * 0xD6E8FEB86659FD93L));
    }

    /** Maps a hash to a double in [0, 1). */
    public static double unit(long hash) {
        return (hash >>> 11) * 0x1.0p-53;
    }
}
