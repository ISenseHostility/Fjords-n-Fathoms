package com.fjordsandfathoms.terrain;

/** The sort of place a column belongs to. Each one is a biome. */
public enum Ground {
    /** Rifts in the sea floor. */
    ABYSS,
    /** The open sea, and most of the dimension. */
    FATHOMS,
    /** Water a player can still dive in, along the coasts. */
    SHALLOWS,
    /** Low green shelves. */
    MEADOW,
    /** High terraces with heather and a few trees. */
    HEATH,
    /** Bare rock and snow. */
    HORNS
}
