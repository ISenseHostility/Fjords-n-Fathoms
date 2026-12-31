package com.fjordsandfathoms.client;

import com.fjordsandfathoms.atlas.Chart;
import com.fjordsandfathoms.terrain.Skerries;
import com.fjordsandfathoms.terrain.Terrain;

/** Draws the Skerries like an old sea chart, one region at a time. */
public final class MapPainter {
    /** Width and height of a drawn region in pixels. */
    public static final int SIZE = 128;
    /** Blocks per pixel. */
    public static final int SCALE = Chart.REGION * 16 / SIZE;
    /** Pixels around the region that are looked at too, so that coasts match at the seams. */
    private static final int MARGIN = 13;
    private static final int WIDE = SIZE + 2 * MARGIN;
    private static final int CHUNK = 16 / SCALE;

    private static final int INK = 0x4A3222;
    private static final int PARCHMENT = 0xD9C299;
    private static final int SHOAL = 0x9DB5A1;
    private static final int OPEN_SEA = 0xC2BD98;
    private static final int RIFT = 0xA5AD98;
    private static final int MEADOW = 0xB4B774;
    private static final int HEATH = 0xC6B074;
    private static final int ROCK = 0xCDBB98;
    private static final int SNOW = 0xF0E7D0;
    /** Ordered dithering, which gives soft edges without any soft pixels. */
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

    private MapPainter() {
    }

    /** Draws a whole region, seen or not. Takes a while, so it runs in the background. */
    public static int[] paint(Terrain terrain, int regionX, int regionZ) {
        Skerries land = terrain.land();
        int originX = regionX * SIZE;
        int originZ = regionZ * SIZE;
        double[] height = new double[WIDE * WIDE];
        int[] colors = new int[WIDE * WIDE];
        float[] coast = new float[WIDE * WIDE];
        for (int z = 0; z < WIDE; z++) {
            for (int x = 0; x < WIDE; x++) {
                Skerries.Column column = land.column((originX + x - MARGIN) * SCALE + SCALE / 2, (originZ + z - MARGIN) * SCALE + SCALE / 2);
                int i = z * WIDE + x;
                height[i] = column.height();
                coast[i] = column.isLand() ? 0 : 1000;
                colors[i] = switch (column.ground()) {
                    case ABYSS -> RIFT;
                    case FATHOMS -> OPEN_SEA;
                    case SHALLOWS -> SHOAL;
                    case MEADOW -> MEADOW;
                    case HEATH -> HEATH;
                    case HORNS -> column.height() > 190 ? SNOW : ROCK;
                };
            }
        }
        measureCoast(coast);

        int[] pixels = new int[SIZE * SIZE];
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                int i = (z + MARGIN) * WIDE + x + MARGIN;
                double dither = (BAYER[(z & 3) << 2 | x & 3] + 0.5) / 16;
                int color = coast[i] == 0 ? land(height, colors[i], i, dither) : sea(coast[i], colors[i], originX + x, originZ + z, dither);
                pixels[z * SIZE + x] = 0xFF000000 | color;
            }
        }
        return pixels;
    }

    /** Fills in how many pixels away from land each pixel is. */
    private static void measureCoast(float[] coast) {
        float diagonal = 1.4142F;
        for (int z = 1; z < WIDE; z++) {
            for (int x = 1; x < WIDE - 1; x++) {
                int i = z * WIDE + x;
                coast[i] = Math.min(coast[i], Math.min(Math.min(coast[i - 1], coast[i - WIDE]) + 1,
                        Math.min(coast[i - WIDE - 1], coast[i - WIDE + 1]) + diagonal));
            }
        }
        for (int z = WIDE - 2; z >= 0; z--) {
            for (int x = WIDE - 2; x > 0; x--) {
                int i = z * WIDE + x;
                coast[i] = Math.min(coast[i], Math.min(Math.min(coast[i + 1], coast[i + WIDE]) + 1,
                        Math.min(coast[i + WIDE + 1], coast[i + WIDE - 1]) + diagonal));
            }
        }
    }

    private static int sea(float coast, int color, int x, int z, double dither) {
        if (coast <= 1.1) {
            return INK;
        }
        // The wash fades from the coast out, and lines of ripples follow the shore, more broken the further out they are.
        double wash = Math.max(0, 1 - coast / MARGIN);
        color = mix(color, SHOAL, step(wash * 0.8, dither, 5));
        double stroke = wave(x, z);
        if (coast > 3 && coast < 4.1 && stroke > -0.55) {
            return mix(color, INK, 0.34);
        }
        if (coast > 6.2 && coast < 7.3 && stroke > -0.05) {
            return mix(color, INK, 0.24);
        }
        if (coast > 10 && coast < 11.1 && stroke > 0.4) {
            return mix(color, INK, 0.16);
        }
        // Little waves on the open sea.
        int cell = hash(Math.floorDiv(x, 24), Math.floorDiv(z, 16));
        if (coast > 12 && (cell & 7) == 0) {
            int dx = Math.floorMod(x, 24) - 6 - (cell >> 4 & 7);
            int dz = Math.floorMod(z, 16) - 5 - (cell >> 8 & 3);
            if (dz == 0 && (dx == 0 || dx == 3 || dx == 4 || dx == 7) || dz == 1 && (dx == 1 || dx == 2 || dx == 5 || dx == 6)) {
                return mix(color, INK, 0.3);
            }
        }
        return color;
    }

    private static int land(double[] height, int color, int i, double dither) {
        // Light from the northwest, as on every old map.
        double east = height[i + 1] - height[i - 1];
        double south = height[i + WIDE] - height[i - WIDE];
        double light = (east + south) / (2 * SCALE) * 0.35;
        light = Math.max(-1, Math.min(1, light));
        color = light > 0 ? mix(color, SNOW, step(light * 0.7, dither, 4)) : mix(color, 0x6B4E36, step(-light * 0.75, dither, 4));
        // A contour line for every 40 blocks.
        double line = Math.floor(height[i] / 40);
        boolean contour = line != Math.floor(height[i + 1] / 40) || line != Math.floor(height[i + WIDE] / 40);
        return contour ? mix(color, INK, 0.38) : color;
    }

    /** Rounds to a few steps, with dithering in between. */
    private static double step(double value, double dither, int steps) {
        return Math.floor(value * steps + dither) / steps;
    }

    private static double wave(int x, int z) {
        return Math.sin(x * 0.31 + Math.sin(z * 0.17) * 2) * 0.6 + Math.sin(z * 0.27 + x * 0.09) * 0.5;
    }

    private static int hash(int x, int z) {
        int hash = (x * 0x1F1F1F1F ^ 0x2C1B3C6D) * 31 + z * 0x2C1B3C6D;
        hash = (hash ^ hash >>> 15) * 0x297A2D39;
        return hash ^ hash >>> 15;
    }

    static int mix(int from, int to, double share) {
        int red = (int) Math.round((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * share);
        int green = (int) Math.round((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * share);
        int blue = (int) Math.round((from & 255) + ((to & 255) - (from & 255)) * share);
        return red << 16 | green << 8 | blue;
    }

    /** Leaves out what nobody has seen yet, with a torn edge around the rest. */
    public static int[] reveal(int[] painted, Chart chart, int regionX, int regionZ) {
        int across = Chart.REGION + 2;
        float[] seen = new float[across * across];
        for (int z = 0; z < across; z++) {
            for (int x = 0; x < across; x++) {
                seen[z * across + x] = chart.isSeen(regionX * Chart.REGION + x - 1, regionZ * Chart.REGION + z - 1) ? 1 : 0;
            }
        }
        int[] pixels = new int[SIZE * SIZE];
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                double chunkX = (x + 0.5) / CHUNK + 0.5;
                double chunkZ = (z + 0.5) / CHUNK + 0.5;
                int i = (int) chunkZ * across + (int) chunkX;
                double fx = chunkX - (int) chunkX;
                double fz = chunkZ - (int) chunkZ;
                double known = (seen[i] * (1 - fx) + seen[i + 1] * fx) * (1 - fz) + (seen[i + across] * (1 - fx) + seen[i + across + 1] * fx) * fz;
                int worldX = regionX * SIZE + x;
                int worldZ = regionZ * SIZE + z;
                if (known < 1) {
                    known += wave(worldX * 3, worldZ * 3) * 0.12 + ((hash(worldX, worldZ) & 15) - 7.5) * 0.012;
                }
                int color = painted[z * SIZE + x];
                if (known >= 0.72) {
                    pixels[z * SIZE + x] = color;
                } else if (known >= 0.5) {
                    pixels[z * SIZE + x] = 0xFF000000 | mix(color & 0xFFFFFF, PARCHMENT, step(1 - (known - 0.5) / 0.22, (BAYER[(z & 3) << 2 | x & 3] + 0.5) / 16, 3) * 0.75);
                }
            }
        }
        return pixels;
    }
}
