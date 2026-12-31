package com.fjordsandfathoms.platform;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Blocks that come in every color. This copy is for 1.20.1 to 26.1. */
public final class ColorMc {
    private ColorMc() {
    }

    /** Red or white. */
    public static Block wool(DyeColor color) {
        return color == DyeColor.RED ? Blocks.RED_WOOL : Blocks.WHITE_WOOL;
    }
}
