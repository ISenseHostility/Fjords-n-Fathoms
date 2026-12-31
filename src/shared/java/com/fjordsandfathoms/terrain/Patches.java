package com.fjordsandfathoms.terrain;

/** Where plants of a kind keep together. All of these run from -1 to 1. */
public record Patches(long seed) {
    public double grove(double x, double z) {
        return Noise.simplex(seed + 201, x / 70, z / 70);
    }

    public double heather(double x, double z) {
        return 0.75 * Noise.simplex(seed + 202, x / 19, z / 19) + 0.25 * Noise.simplex(seed + 203, x / 5, z / 5);
    }

    public double weed(double x, double z) {
        return Noise.simplex(seed + 204, x / 23, z / 23);
    }
}
