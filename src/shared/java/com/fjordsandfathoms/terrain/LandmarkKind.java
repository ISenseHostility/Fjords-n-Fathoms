package com.fjordsandfathoms.terrain;

import java.util.Locale;

/**
 * What the atlas can mark. The order is the order of the icons in the atlas texture and of the numbers in saved worlds, so
 * new kinds go at the end.
 */
public enum LandmarkKind {
    /** The fog bank at 0, 0 that leads back to the Overworld. */
    FOG_BANK(400, 10, 60, false),
    /** A camp with a signal fire. Its smoke can be seen from far away. */
    SMOKE_SIGNAL(360, 24, 14, false),
    /** A ring of standing stones. Reading the middle one draws the whole island. */
    RUNESTONE(110, 4, 8, false),
    /** A stranded longship. */
    WRECK(130, 6, 12, false),
    /** An old watchtower. */
    WATCHTOWER(260, 16, 10, false),
    /** Two columns of bubbles: one pulls down to the sea floor, the other carries back up. */
    MAELSTROM(140, 2, 12, false),
    /** A drowned hall on the sea floor. */
    SUNKEN_HALL(56, 4, 14, true),
    /** The highest peak of an island. */
    HORN(480, 0, 14, false);

    /** The furthest that any of them can be spotted. */
    public static final int FURTHEST_SIGHT = 480;

    private final int sight;
    private final int rise;
    private final int reach;
    private final boolean deep;

    LandmarkKind(int sight, int rise, int reach, boolean deep) {
        this.sight = sight;
        this.rise = rise;
        this.reach = reach;
        this.deep = deep;
    }

    /** How far away it can be spotted, in blocks. */
    public int sight() {
        return sight;
    }

    /** How far its most visible part sticks out above its position. */
    public int rise() {
        return rise;
    }

    /** How close someone has to come before it counts as explored. */
    public int reach() {
        return reach;
    }

    /** Whether it lies on the sea floor, out of sight from the surface. */
    public boolean deep() {
        return deep;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static LandmarkKind byIndex(int index) {
        LandmarkKind[] all = values();
        return index >= 0 && index < all.length ? all[index] : FOG_BANK;
    }
}
