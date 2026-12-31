package com.fjordsandfathoms.world;

import com.fjordsandfathoms.Content;
import com.fjordsandfathoms.terrain.Dice;
import com.fjordsandfathoms.terrain.Ground;
import com.fjordsandfathoms.terrain.Skerries;
import com.fjordsandfathoms.terrain.Terrain;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Ores. They sit close to the surface, because there are no caves: they are found by climbing and diving, not by digging. */
final class Veins {
    private final WorldGenLevel level;
    private final Terrain terrain;
    private final Set<Block> rock = Set.of(Content.fjordstone, Content.fathomstone, Blocks.ANDESITE, Blocks.TUFF, Blocks.CALCITE);

    Veins(WorldGenLevel level, Terrain terrain) {
        this.level = level;
        this.terrain = terrain;
    }

    void place(int chunkX, int chunkZ) {
        Dice dice = Dice.at(terrain.seed() ^ 0x4F524553L, chunkX, chunkZ);
        for (int i = 0; i < 16; i++) {
            int x = (chunkX << 4) + dice.below(16);
            int z = (chunkZ << 4) + dice.below(16);
            Skerries.Column column = terrain.land().column(x, z);
            int y = nearSurface(x, z, dice);
            Ground ground = column.ground();
            if (column.isLand()) {
                // The first few spots are for silver, so that horns have the same amount of coal and iron as other places.
                if (i < 7) {
                    if (ground == Ground.HORNS && y > 100) {
                        vein(x, y, z, dice.whole(2, 5), Content.hornsilverOre, dice);
                    }
                } else if (i < 11) {
                    vein(x, y, z, dice.whole(4, 9), Blocks.COAL_ORE, dice);
                } else if (i < 14 && y < 130) {
                    vein(x, y, z, dice.whole(2, 5), Blocks.IRON_ORE, dice);
                }
            } else if (column.height() < -80 && (ground == Ground.ABYSS ? i < 6 : i < 2)) {
                vein(x, y, z, dice.whole(1, 3), Content.fathomiteOre, dice);
            }
        }
    }

    /** A height that is likely to show, on flat ground and in the face of a cliff. */
    private int nearSurface(int x, int z, Dice dice) {
        int top = terrain.land().height(x, z);
        int lowest = Math.min(Math.min(terrain.land().height(x + 1, z), terrain.land().height(x - 1, z)),
                Math.min(terrain.land().height(x, z + 1), terrain.land().height(x, z - 1)));
        return top - 1 - dice.below(Math.max(3, top - lowest + 2));
    }

    /** Replaces rock along a short random walk. */
    void vein(int x, int y, int z, int size, Block ore, Dice dice) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
        BlockState state = ore.defaultBlockState();
        for (int step = 0, placed = 0; step < size * 4 && placed < size; step++) {
            if (rock.contains(level.getBlockState(pos).getBlock())) {
                level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                placed++;
            }
            int way = dice.below(6);
            pos.move(way == 0 ? 1 : way == 1 ? -1 : 0, way == 2 ? 1 : way == 3 ? -1 : 0, way == 4 ? 1 : way == 5 ? -1 : 0);
        }
    }
}
