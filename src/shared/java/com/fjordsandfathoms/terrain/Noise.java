package com.fjordsandfathoms.terrain;

/** Seeded noise and hashing with no tables, so that it costs nothing to set up on the client for the atlas. */
final class Noise {
    private static final double SKEW = 0.5 * (Math.sqrt(3) - 1);
    private static final double UNSKEW = (3 - Math.sqrt(3)) / 6;
    private static final int DIRECTIONS = 32;
    private static final double[] GRADIENT_X = new double[DIRECTIONS];
    private static final double[] GRADIENT_Y = new double[DIRECTIONS];

    static {
        for (int i = 0; i < DIRECTIONS; i++) {
            double angle = (i + 0.5) * 2 * Math.PI / DIRECTIONS;
            GRADIENT_X[i] = StrictMath.cos(angle);
            GRADIENT_Y[i] = StrictMath.sin(angle);
        }
    }

    private Noise() {
    }

    static long hash(long seed, long a, long b) {
        // Mixed in between, because otherwise (-1, 1) and (1, -1) would give the same number.
        long h = seed ^ a * 0x9E3779B97F4A7C15L;
        h = (h ^ h >>> 32) * 0xC2B2AE3D27D4EB4FL + b * 0x165667B19E3779F9L;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return h ^ h >>> 31;
    }

    /** Simplex noise from -1 to 1. */
    static double simplex(long seed, double x, double y) {
        double s = (x + y) * SKEW;
        long i = floor(x + s);
        long j = floor(y + s);
        double t = (i + j) * UNSKEW;
        double x0 = x - (i - t);
        double y0 = y - (j - t);
        int i1 = x0 > y0 ? 1 : 0;
        int j1 = 1 - i1;
        double sum = corner(seed, i, j, x0, y0)
                + corner(seed, i + i1, j + j1, x0 - i1 + UNSKEW, y0 - j1 + UNSKEW)
                + corner(seed, i + 1, j + 1, x0 - 1 + 2 * UNSKEW, y0 - 1 + 2 * UNSKEW);
        return Math.max(-1, Math.min(1, sum * 99.2));
    }

    private static double corner(long seed, long i, long j, double x, double y) {
        double falloff = 0.5 - x * x - y * y;
        if (falloff <= 0) {
            return 0;
        }
        int direction = (int) (hash(seed, i, j) >>> 40) & DIRECTIONS - 1;
        falloff *= falloff;
        return falloff * falloff * (GRADIENT_X[direction] * x + GRADIENT_Y[direction] * y);
    }

    /** Several layers of noise, each half the size and strength of the one before. */
    static double layered(long seed, double x, double y, int layers) {
        double sum = 0;
        double strength = 1;
        double total = 0;
        for (int layer = 0; layer < layers; layer++) {
            sum += strength * simplex(seed + layer * 7919L, x, y);
            total += strength;
            strength *= 0.5;
            x *= 2.03;
            y *= 2.03;
        }
        return sum / total;
    }

    /** Sharp crests at 1, falling away to 0. */
    static double ridged(long seed, double x, double y, int layers) {
        double sum = 0;
        double strength = 1;
        double total = 0;
        for (int layer = 0; layer < layers; layer++) {
            sum += strength * (1 - Math.abs(simplex(seed + layer * 6101L, x, y)));
            total += strength;
            strength *= 0.5;
            x *= 2.07;
            y *= 2.07;
        }
        return sum / total;
    }

    static long floor(double value) {
        long whole = (long) value;
        return value < whole ? whole - 1 : whole;
    }

    static double clamp(double value) {
        return value < 0 ? 0 : value > 1 ? 1 : value;
    }

    /** 0 below {@code from}, 1 above {@code to}, and an S curve between them. */
    static double smooth(double from, double to, double value) {
        double t = clamp((value - from) / (to - from));
        return t * t * (3 - 2 * t);
    }

    static double lerp(double t, double from, double to) {
        return from + t * (to - from);
    }

    /** The larger of the two, with the crease between them rounded off over {@code radius}. */
    static double smoothMax(double a, double b, double radius) {
        double t = clamp(0.5 + 0.5 * (a - b) / radius);
        return lerp(t, b, a) + radius * t * (1 - t);
    }
}
