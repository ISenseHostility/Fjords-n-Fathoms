package com.fjordsandfathoms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A block that does something when used. This copy is for 1.21.1 and later. */
abstract class UsableBlock extends Block {
    protected UsableBlock(Properties properties) {
        super(properties);
    }

    protected abstract void use(Level level, BlockPos pos, Player player);

    @Override
    protected final InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        use(level, pos, player);
        return InteractionResult.SUCCESS;
    }
}
