package com.fjordsandfathoms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.SeagrassBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A glowing plant of the deep. */
public final class LanternweedBlock extends SeagrassBlock {
    public LanternweedBlock(Properties properties) {
        super(properties);
    }

    /** Bone meal would turn it into ordinary tall seagrass. */
    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return false;
    }
}
