package com.fjordsandfathoms.world;

import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.terrain.Dice;
import com.fjordsandfathoms.terrain.Landmark;
import com.fjordsandfathoms.terrain.Terrain;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;

/** A building site. Positions are relative to the landmark, and the whole site can be turned. */
final class Site {
    final WorldGenLevel level;
    final Dice dice;
    private final Terrain terrain;
    private final Landmark landmark;
    private final Rotation turn;

    Site(WorldGenLevel level, Terrain terrain, Landmark landmark) {
        this.level = level;
        this.terrain = terrain;
        this.landmark = landmark;
        this.dice = new Dice(landmark.seed());
        this.turn = Rotation.values()[dice.below(4)];
    }

    BlockPos at(int x, int y, int z) {
        return new BlockPos(x, 0, z).rotate(turn).offset(landmark.x(), landmark.y() + y, landmark.z());
    }

    /** The first free height above the untouched ground, relative to the landmark. */
    int ground(int x, int z) {
        BlockPos pos = at(x, 0, z);
        return terrain.land().height(pos.getX(), pos.getZ()) - landmark.y();
    }

    BlockState get(int x, int y, int z) {
        return level.getBlockState(at(x, y, z));
    }

    void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    /** Places a block, turned along with the site, and full of water if there was water. */
    void set(int x, int y, int z, BlockState state) {
        BlockPos pos = at(x, y, z);
        BlockState turned = state.rotate(turn);
        if (turned.hasProperty(BlockStateProperties.WATERLOGGED)) {
            turned = turned.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
        }
        level.setBlock(pos, turned, Block.UPDATE_CLIENTS);
    }

    /** Makes a chest or barrel that is already placed roll its contents when it is first opened. */
    void loot(int x, int y, int z, String table) {
        Mc.fillWithLoot(level, at(x, y, z), table);
    }

    /** Fills from {@code y} down until it meets the ground, so that nothing hangs over an edge. */
    void support(int x, int y, int z, Block block) {
        for (int down = y; down >= Math.min(y, ground(x, z)) - 1 && down > y - 24; down--) {
            set(x, down, z, block);
        }
    }

    /** Removes the ground that sticks out above {@code y}. */
    void clear(int x, int y, int z, int height) {
        for (int up = y; up < y + height; up++) {
            if (!get(x, up, z).isAir()) {
                set(x, up, z, Blocks.AIR);
            }
        }
    }

    static boolean inCircle(int x, int z, double radius) {
        return x * x + z * z <= radius * radius;
    }
}
