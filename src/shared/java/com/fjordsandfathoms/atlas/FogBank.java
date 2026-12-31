package com.fjordsandfathoms.atlas;

/**
 * A fog bank on an ocean of the Overworld.
 *
 * @param approach the direction it was last entered from, in radians. Whoever comes back leaves the fog on that side.
 */
public record FogBank(int x, int z, double approach) {
    /** Boats that get this close to the middle end up on the other side. */
    public static final double HEART = 11;
    /** Travellers come out about this far from the middle of the other bank. */
    public static final double EXIT = 38;
    /** Where the fog starts to close in. */
    public static final double EDGE = 78;

    double distance(double fromX, double fromZ) {
        return Math.hypot(x + 0.5 - fromX, z + 0.5 - fromZ);
    }

    FogBank enteredFrom(double fromX, double fromZ) {
        return new FogBank(x, z, Math.atan2(fromZ - z, fromX - x));
    }

    String save() {
        return x + "," + z + "," + approach;
    }

    static FogBank load(String text) {
        String[] parts = text.split(",");
        return new FogBank(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Double.parseDouble(parts[2]));
    }
}
