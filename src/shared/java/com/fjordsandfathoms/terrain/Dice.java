package com.fjordsandfathoms.terrain;

/** A small random source that gives the same numbers on every Java and Minecraft version. */
public final class Dice {
    private long state;

    public Dice(long seed) {
        state = seed;
    }

    /** For one place, so that the order in which places are visited does not matter. */
    public static Dice at(long seed, int x, int z) {
        return new Dice(Noise.hash(seed, x, z));
    }

    private long next() {
        state += 0x9E3779B97F4A7C15L;
        long h = state;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return h ^ h >>> 31;
    }

    public double unit() {
        return (next() >>> 11) * 0x1.0p-53;
    }

    public double between(double from, double to) {
        return from + unit() * (to - from);
    }

    public int below(int limit) {
        return (int) (unit() * limit);
    }

    /** A whole number, both ends included. */
    public int whole(int from, int to) {
        return from + below(to - from + 1);
    }

    public boolean chance(double chance) {
        return unit() < chance;
    }
}
