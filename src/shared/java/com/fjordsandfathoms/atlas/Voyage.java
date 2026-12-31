package com.fjordsandfathoms.atlas;

/** What the mod remembers about one player. */
final class Voyage {
    final Chart chart = new Chart();
    /** The fog bank that the player's map points to, or null before the map was used for the first time. */
    FogBank bank;
}
