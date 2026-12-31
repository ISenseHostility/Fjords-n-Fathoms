package com.fjordsandfathoms.block;

import com.fjordsandfathoms.atlas.Navigator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Whoever carries an antique map and reads the runes learns what else there is on the island. */
public final class RunestoneBlock extends UsableBlock {
    public RunestoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void use(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer reader) {
            Navigator.readRunes(reader, pos);
        }
    }
}
