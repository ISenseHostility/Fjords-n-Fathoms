package com.fjordsandfathoms.terrain;

import java.util.Arrays;

/** Decides what every block of a column is made of: layers of rock, with soil, snow, gravel or mud on top. */
public final class Strata {
    public static final int HEIGHT = Skerries.MAX_Y - Skerries.MIN_Y;
    /** Ground that climbs more than this many blocks per block is bare rock. */
    private static final double STEEP = 2.3;

    private final Skerries land;
    private final long seed;

    public Strata(Skerries land) {
        this.land = land;
        this.seed = land.seed();
    }

    /**
     * Fills in one column, from the bottom of the world up. Everything above the water or the ground becomes null, for air.
     *
     * @return the first free height above the ground, on land and under water
     */
    public int fill(int x, int z, Material[] into) {
        Skerries.Column column = land.column(x, z);
        int top = land.height(x, z);
        double deep = -14 + 9 * Noise.simplex(seed + 101, x / 45.0, z / 45.0);
        double tilt = 7 * Noise.simplex(seed + 102, x / 130.0, z / 130.0) + 1.5 * Noise.simplex(seed + 103, x / 23.0, z / 23.0);
        for (int y = Skerries.MIN_Y; y < top; y++) {
            into[y - Skerries.MIN_Y] = rock(x, y, z, deep, tilt);
        }
        surface(column, x, z, top, into);
        if (top < Skerries.SEA_LEVEL) {
            Arrays.fill(into, top - Skerries.MIN_Y, Skerries.SEA_LEVEL - Skerries.MIN_Y, Material.WATER);
            Arrays.fill(into, Skerries.SEA_LEVEL - Skerries.MIN_Y, HEIGHT, null);
        } else {
            Arrays.fill(into, top - Skerries.MIN_Y, HEIGHT, null);
        }
        return top;
    }

    /** How steeply the ground climbs here, in blocks per block. */
    public double slope(int x, int z) {
        double alongX = Math.abs(land.column(x + 1, z).height() - land.column(x - 1, z).height());
        double alongZ = Math.abs(land.column(x, z + 1).height() - land.column(x, z - 1).height());
        return Math.max(alongX, alongZ) / 2;
    }

    /** Whether plants find soil here. */
    public boolean isGreen(int x, int z) {
        Skerries.Column column = land.column(x, z);
        return column.height() > Skerries.SEA_LEVEL + 1.5 && isSoil(column, x, z, slope(x, z)) && !isSnowy(column, x, z);
    }

    private boolean isSoil(Skerries.Column column, int x, int z, double slope) {
        // On the horns only ledges hold soil, and fewer of them the higher up.
        double patchy = column.bare() * (1.1 + 0.9 * Noise.simplex(seed + 111, x / 13.0, z / 13.0)) + (column.height() - 150) / 160;
        return slope < Noise.lerp(Noise.clamp(patchy), STEEP, 0.5);
    }

    private boolean isSnowy(Skerries.Column column, int x, int z) {
        return column.height() > 196 + 16 * Noise.simplex(seed + 112, x / 37.0, z / 37.0);
    }

    private Material rock(int x, int y, int z, double deep, double tilt) {
        int bottom = y - Skerries.MIN_Y;
        long roll = Noise.hash(seed ^ y * 0x5DEECE66DL, x, z);
        if (bottom < 5 && bottom <= (roll >>> 60) % 5) {
            return Material.BEDROCK;
        }
        double layer = Noise.simplex(seed + 104, (y + tilt) / 9.0, 5);
        // The two rocks grade into each other over a few blocks.
        if (y < deep + (roll >>> 40 & 7) - 3) {
            return layer > 0.8 ? Material.TUFF : Material.FATHOMSTONE;
        }
        if (layer > 0.66) {
            return Material.ANDESITE;
        }
        if (layer < -0.78) {
            return Material.TUFF;
        }
        // Veins of white quartz run up and down through the layers.
        double vein = Math.abs(Noise.simplex(seed + 105, (x + z * 0.4 + y * 0.3) / 60.0, (z - x * 0.4) / 60.0));
        return vein < 0.008 ? Material.CALCITE : Material.FJORDSTONE;
    }

    private void surface(Skerries.Column column, int x, int z, int top, Material[] into) {
        double slope = slope(x, z);
        double patch = Noise.simplex(seed + 121, x / 24.0, z / 24.0);
        double grain = Noise.simplex(seed + 122, x / 7.0, z / 7.0);
        if (top <= Skerries.SEA_LEVEL) {
            if (slope > 2) {
                return;
            }
            if (top > Skerries.SEA_LEVEL - 26) {
                cover(into, top, 3, patch > 0.35 ? Material.SAND : patch < -0.62 ? Material.CLAY : Material.GRAVEL);
            } else if (patch + grain * 0.4 > 0.3) {
                cover(into, top, 2, Material.GRAVEL);
            } else if (patch + grain * 0.4 < -0.35) {
                cover(into, top, 2, Material.MUD);
            }
            return;
        }
        if (top <= Skerries.SEA_LEVEL + 2 && slope < 1.6 && column.bare() < 0.5) {
            cover(into, top, 3, patch > 0.3 ? Material.SAND : Material.GRAVEL);
        } else if (isSnowy(column, x, z)) {
            if (slope < 3.4 + grain) {
                cover(into, top, slope < 1.5 ? 3 : 1, Material.SNOW);
            }
        } else if (isSoil(column, x, z, slope)) {
            cover(into, top, slope < 1.2 ? 4 : 2, Material.DIRT);
            into[top - 1 - Skerries.MIN_Y] = column.bare() > 0.4 && grain > 0.2 ? Material.MOSS : Material.GRASS;
        }
    }

    private static void cover(Material[] into, int top, int thickness, Material material) {
        for (int y = Math.max(top - thickness, Skerries.MIN_Y + 5); y < top; y++) {
            into[y - Skerries.MIN_Y] = material;
        }
    }
}
