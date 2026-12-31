package com.fjordsandfathoms.terrain;

/**
 * The plan of one island: a long spine with land around it, cut by fjords, with horns standing on it.
 *
 * @param x      middle of the spine
 * @param cos    direction of the spine
 * @param length half the length of the spine
 * @param width  distance from the spine to the coast
 * @param rise   how high the terraces climb inland
 * @param ridge  height of the wall of mountains along the spine, 0 for none
 * @param fjords how deep the sea cuts into the land, 0 to 1
 */
public record Island(int cellX, int cellZ, long seed, double x, double z, double cos, double sin, double length, double width,
                     double rise, double ridge, double fjords, Horn[] horns, Tarn tarn) {
    /** A sharp peak. */
    public record Horn(double x, double z, double radius, double height) {
    }

    /** A small deep lake behind the mountains, level with the sea. */
    public record Tarn(double x, double z, double radius) {
    }

    /** Beyond this distance from the middle the island changes nothing. */
    double reach() {
        return length + width * 1.4 + 150;
    }

    double alongSpine(double worldX, double worldZ) {
        return (worldX - x) * cos + (worldZ - z) * sin;
    }

    double acrossSpine(double worldX, double worldZ) {
        return (worldZ - z) * cos - (worldX - x) * sin;
    }

    public String name() {
        return Names.island(seed);
    }
}
