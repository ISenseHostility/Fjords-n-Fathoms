package com.fjordsandfathoms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A block that does something when used. This copy is for 1.20.1. */
abstract class UsableBlock extends Block {
    protected UsableBlock(Properties properties) {
        super(properties);
    }

    protected abstract void use(Level level, BlockPos pos, Player player);

    @Override
    @SuppressWarnings("deprecation")
    public final InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        use(level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
