package com.fjordsandfathoms.terrain;

/** What the ground is made of, before the world generator turns it into blocks. */
public enum Material {
    WATER(0x2E5A72),
    BEDROCK(0x333333),
    /** Dark rock of the deep, and of the sea floor. */
    FATHOMSTONE(0x3A444E),
    /** The rock of the islands. */
    FJORDSTONE(0x7C8286),
    /** Thin layers in the cliffs. */
    ANDESITE(0x8A8B8B),
    TUFF(0x6C6D66),
    CALCITE(0xDFE0DC),
    GRAVEL(0x837F7E),
    SAND(0xD8CB9B),
    CLAY(0xA0A6B2),
    MUD(0x3C3A3D),
    DIRT(0x866043),
    GRASS(0x7BA455),
    MOSS(0x5A6F2C),
    SNOW(0xF4FBFB);

    private final int color;

    Material(int color) {
        this.color = color;
    }

    /** For maps and previews. */
    public int color() {
        return color;
    }
}
