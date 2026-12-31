package com.fjordsandfathoms.terrain;

/**
 * Something worth finding.
 *
 * @param y    the first free block above the ground, or the sea level for what floats on it
 * @param seed for details that differ between two of the same kind
 */
public record Landmark(LandmarkKind kind, int x, int y, int z, long seed) {
    /** No two landmarks of one kind share a column, so this is enough to tell them apart. */
    public long id() {
        return id(kind, x, z);
    }

    public static long id(LandmarkKind kind, int x, int z) {
        return (long) kind.ordinal() << 58 | (x & 0x1FFFFFFFL) << 29 | z & 0x1FFFFFFFL;
    }

    public static LandmarkKind kind(long id) {
        return LandmarkKind.byIndex((int) (id >>> 58));
    }

    public static int x(long id) {
        return (int) (id << 6 >> 35);
    }

    public static int z(long id) {
        return (int) (id << 35 >> 35);
    }

    public double distance(double fromX, double fromZ) {
        double dx = x + 0.5 - fromX;
        double dz = z + 0.5 - fromZ;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
