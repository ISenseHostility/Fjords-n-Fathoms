package com.fjordsandfathoms.world;

import com.fjordsandfathoms.Content;
import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.terrain.Dice;
import com.fjordsandfathoms.terrain.Ground;
import com.fjordsandfathoms.terrain.Landmark;
import com.fjordsandfathoms.terrain.Patches;
import com.fjordsandfathoms.terrain.Skerries;
import com.fjordsandfathoms.terrain.Terrain;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Grass, heather, trees, and what grows under water. */
final class Greenery {
    private static final Block[] FLOWERS = {Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET, Blocks.DANDELION};

    private final WorldGenLevel level;
    private final Terrain terrain;
    private final Patches patches;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    Greenery(WorldGenLevel level, Terrain terrain) {
        this.level = level;
        this.terrain = terrain;
        this.patches = new Patches(terrain.seed());
    }

    void place(int chunkX, int chunkZ) {
        Dice dice = Dice.at(terrain.seed() ^ 0x475245454EL, chunkX, chunkZ);
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        List<Landmark> sites = terrain.landmarks().around(startX + 8, startZ + 8, 12 + LandmarkBuilder.WIDEST);
        sites.removeIf(site -> LandmarkBuilder.width(site.kind()) == 0);

        double grove = patches.grove(startX + 8, startZ + 8);
        int trees = grove > 0.12 ? dice.whole(2, 6) : dice.chance(0.25) ? 1 : 0;
        for (int i = 0; i < trees; i++) {
            int x = startX + dice.below(16);
            int z = startZ + dice.below(16);
            Ground ground = terrain.land().column(x, z).ground();
            if (terrain.strata().isGreen(x, z) && terrain.strata().slope(x, z) < 1.1 && isFree(sites, x, z, 3)) {
                if (ground == Ground.MEADOW) {
                    birch(x, terrain.land().height(x, z), z, dice);
                } else {
                    spruce(x, terrain.land().height(x, z), z, dice);
                }
            }
        }
        for (int x = startX; x < startX + 16; x++) {
            for (int z = startZ; z < startZ + 16; z++) {
                Skerries.Column column = terrain.land().column(x, z);
                if (!isFree(sites, x, z, 0)) {
                    continue;
                }
                int y = terrain.land().height(x, z);
                if (column.isLand()) {
                    if (terrain.strata().isGreen(x, z)) {
                        meadow(column.ground(), x, y, z, dice);
                    }
                } else if (y >= Skerries.SEA_LEVEL - 26) {
                    shallows(x, y, z, dice);
                } else if (dice.chance(patches.weed(x, z) > 0.42 ? 0.09 : 0.002) && terrain.strata().slope(x, z) < 2) {
                    put(x, y, z, Content.lanternweed.defaultBlockState());
                }
            }
        }
    }

    private static boolean isFree(List<Landmark> sites, int x, int z, int margin) {
        for (Landmark site : sites) {
            if (site.distance(x + 0.5, z + 0.5) < LandmarkBuilder.width(site.kind()) + margin) {
                return false;
            }
        }
        return true;
    }

    private void put(int x, int y, int z, BlockState state) {
        pos.set(x, y, z);
        if (state.canSurvive(level, pos)) {
            BlockState before = level.getBlockState(pos);
            if (before.isAir() || before.getBlock() == Blocks.WATER && !state.getFluidState().isEmpty()) {
                level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    private void meadow(Ground ground, int x, int y, int z, Dice dice) {
        double heather = patches.heather(x, z);
        if (ground == Ground.HEATH && heather > 0.1 && dice.chance(Math.min(0.6, heather * 1.6))) {
            put(x, y, z, Content.heather.defaultBlockState());
        } else if (dice.chance(0.2)) {
            put(x, y, z, Mc.shortGrass().defaultBlockState());
        } else if (ground == Ground.HEATH && dice.chance(0.035)) {
            put(x, y, z, Blocks.FERN.defaultBlockState());
        } else if (ground == Ground.HEATH && dice.chance(0.004)) {
            put(x, y, z, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));
        } else if (ground == Ground.MEADOW && dice.chance(0.022)) {
            // Each kind of flower keeps to its own part of the island.
            int kind = (int) Math.floor((patches.heather(x * 0.4, z * 0.4) + 1) * 2);
            put(x, y, z, FLOWERS[Math.max(0, Math.min(FLOWERS.length - 1, kind))].defaultBlockState());
        }
    }

    private void shallows(int x, int y, int z, Dice dice) {
        int depth = Skerries.SEA_LEVEL - y;
        double weed = patches.weed(x, z);
        if (depth > 3 && weed > 0.15 && dice.chance(0.16)) {
            int length = dice.whole(2, Math.min(depth - 1, 18));
            for (int i = 0; i < length; i++) {
                put(x, y + i, z, i < length - 1 ? Blocks.KELP_PLANT.defaultBlockState()
                        : Blocks.KELP.defaultBlockState().setValue(GrowingPlantHeadBlock.AGE, 20 + dice.below(5)));
            }
        } else if (depth > 0 && dice.chance(weed < -0.1 ? 0.3 : 0.06)) {
            put(x, y, z, Blocks.SEAGRASS.defaultBlockState());
        }
    }

    /** Small and wide, bent down by the wind. */
    private void birch(int x, int y, int z, Dice dice) {
        int height = dice.whole(3, 5);
        int crownX = x + dice.whole(-1, 1);
        int crownZ = z + dice.whole(-1, 1);
        for (int dy = -1; dy <= 2; dy++) {
            int radius = dy == 2 ? 0 : dy == 1 ? 1 : 2;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) < radius * 2 || radius == 1 && dice.chance(0.4)) {
                        leaf(crownX + dx, y + height - 1 + dy, crownZ + dz, x, y + height - 1, z, Blocks.BIRCH_LEAVES);
                    }
                }
            }
        }
        trunk(x, y, z, height, Blocks.BIRCH_LOG);
    }

    private void spruce(int x, int y, int z, Dice dice) {
        int height = dice.whole(5, 9);
        int bare = dice.whole(1, 2);
        for (int dy = bare; dy <= height; dy++) {
            int fromTop = height - dy;
            int radius = fromTop == 0 ? 0 : fromTop < 3 ? fromTop % 2 : 1 + (fromTop + 1) % 2;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (radius == 0 || Math.abs(dx) + Math.abs(dz) < radius * 2) {
                        leaf(x + dx, y + dy, z + dz, x, Math.min(y + dy, y + height - 1), z, Blocks.SPRUCE_LEAVES);
                    }
                }
            }
        }
        trunk(x, y, z, height, Blocks.SPRUCE_LOG);
    }

    private void trunk(int x, int y, int z, int height, Block log) {
        pos.set(x, y - 1, z);
        level.setBlock(pos, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int i = 0; i < height; i++) {
            level.setBlock(pos.set(x, y + i, z), log.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Leaves wither unless they know how far away the nearest log is. */
    private void leaf(int x, int y, int z, int logX, int logY, int logZ, Block leaves) {
        int distance = Math.max(1, Math.abs(x - logX) + Math.abs(y - logY) + Math.abs(z - logZ));
        pos.set(x, y, z);
        BlockState before = level.getBlockState(pos);
        if (before.isAir() || before.canBeReplaced() && before.getFluidState().isEmpty()) {
            level.setBlock(pos, leaves.defaultBlockState().setValue(LeavesBlock.DISTANCE, Math.min(6, distance)), Block.UPDATE_CLIENTS);
        }
    }
}
