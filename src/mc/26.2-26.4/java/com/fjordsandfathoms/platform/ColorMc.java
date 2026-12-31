package com.fjordsandfathoms.platform;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Blocks that come in every color. This copy is for 26.2 and later. */
public final class ColorMc {
    private ColorMc() {
    }

    public static Block wool(DyeColor color) {
        return Blocks.WOOL.pick(color);
    }
}
