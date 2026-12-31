package com.fjordsandfathoms.world;

import com.fjordsandfathoms.Content;
import com.fjordsandfathoms.platform.ColorMc;
import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.terrain.Landmark;
import com.fjordsandfathoms.terrain.LandmarkKind;
import com.fjordsandfathoms.terrain.Terrain;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Builds everything that the atlas can mark. */
final class LandmarkBuilder {
    /** The largest {@link #width}. */
    static final int WIDEST = 11;

    private LandmarkBuilder() {
    }

    /** No plants grow this close to the middle. */
    static int width(LandmarkKind kind) {
        return switch (kind) {
            case FOG_BANK, HORN -> 0;
            case SMOKE_SIGNAL, RUNESTONE -> 6;
            case WATCHTOWER -> 5;
            case WRECK, SUNKEN_HALL -> 11;
            case MAELSTROM -> 10;
        };
    }

    static void build(WorldGenLevel level, Terrain terrain, Landmark landmark) {
        Site site = new Site(level, terrain, landmark);
        switch (landmark.kind()) {
            case FOG_BANK -> {
            }
            case SMOKE_SIGNAL -> smokeSignal(site);
            case RUNESTONE -> runestone(site);
            case WRECK -> wreck(site);
            case WATCHTOWER -> watchtower(site);
            case MAELSTROM -> maelstrom(site);
            case SUNKEN_HALL -> sunkenHall(site);
            case HORN -> horn(site, new Veins(level, terrain), landmark);
        }
    }

    // --- shared pieces

    /** A level round floor, with the ground above it cut away. */
    private static void floor(Site site, double radius, int headroom, Block top, Block below) {
        int reach = (int) Math.ceil(radius);
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                if (Site.inCircle(x, z, radius)) {
                    site.clear(x, 0, z, headroom);
                    site.support(x, -2, z, below);
                    site.set(x, -1, z, top);
                }
            }
        }
    }

    private static Block bricks(Site site) {
        return site.dice.chance(0.2) ? Content.fjordstone : Content.fjordstoneBricks;
    }

    private static BlockState stairs(Block stairs, Direction facing, Half half) {
        return stairs.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half);
    }

    private static BlockState slab(Block slab, SlabType type) {
        return slab.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    private static BlockState log(Block log, Direction.Axis axis) {
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    private static void chest(Site site, int x, int y, int z, Direction facing, String table) {
        site.set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
        site.loot(x, y, z, table);
    }

    private static void barrel(Site site, int x, int y, int z, String table) {
        site.set(x, y, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        site.loot(x, y, z, table);
    }

    private static void lantern(Site site, int x, int y, int z, boolean hanging) {
        site.set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hanging));
    }

    // --- landmarks

    /** A signal fire on a cairn, next to a shelter with whatever its keeper left behind. */
    private static void smokeSignal(Site site) {
        floor(site, 4.3, 7, Blocks.COARSE_DIRT, Content.fjordstone);
        for (int i = 0; i < 14; i++) {
            int x = site.dice.whole(-4, 4);
            int z = site.dice.whole(-4, 4);
            if (Site.inCircle(x, z, 4.3)) {
                site.set(x, -1, z, site.dice.chance(0.5) ? Blocks.GRAVEL : Blocks.DIRT_PATH);
            }
        }
        // The cairn. Hay under a campfire makes the smoke rise much higher.
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                boolean corner = x != 0 && z != 0;
                site.set(x, 0, z, corner ? Content.fjordstoneBrickSlab : bricks(site));
            }
        }
        site.set(0, 1, 0, Blocks.HAY_BLOCK);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            site.set(side.getStepX(), 1, side.getStepZ(), stairs(Content.fjordstoneBrickStairs, side.getOpposite(), Half.BOTTOM));
        }
        site.set(0, 2, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, true));

        // The shelter: a low roof of driftwood that leans on two posts.
        for (int x = -2; x <= 2; x++) {
            site.set(x, 0, -4, Math.abs(x) == 2 ? Blocks.SPRUCE_LOG : Blocks.SPRUCE_PLANKS);
            site.set(x, 1, -4, slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
            site.set(x, 2, -3, slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
        }
        for (int x = -2; x <= 2; x += 4) {
            site.set(x, 0, -3, Blocks.SPRUCE_FENCE);
            site.set(x, 1, -3, Blocks.SPRUCE_FENCE);
        }
        barrel(site, -1, 0, -3, "smoke_signal");
        site.set(1, 0, -3, Blocks.HAY_BLOCK);
        lantern(site, 0, 1, -3, true);
        site.set(3, 0, 1, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z));
        site.set(3, 0, 2, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z));
        site.set(-3, 0, 2, log(Blocks.SPRUCE_LOG, Direction.Axis.X));
    }

    /** The runestone stands in the middle of a ring of older, plain stones. */
    private static void runestone(Site site) {
        floor(site, 2.6, 6, Blocks.MOSS_BLOCK, Content.fjordstone);
        site.set(0, -1, 0, Content.fjordstoneBricks);
        site.set(0, 0, 0, Content.fjordstoneBricks);
        site.set(0, 1, 0, Content.runestone);
        site.set(0, 2, 0, Content.runestone);
        site.set(0, 3, 0, slab(Content.fjordstoneBrickSlab, SlabType.BOTTOM));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            site.set(side.getStepX(), 0, side.getStepZ(), stairs(Content.fjordstoneBrickStairs, side.getOpposite(), Half.BOTTOM));
        }
        int stones = site.dice.whole(6, 8);
        for (int i = 0; i < stones; i++) {
            double angle = Math.PI * 2 * i / stones;
            int x = (int) Math.round(StrictMath.cos(angle) * 5);
            int z = (int) Math.round(StrictMath.sin(angle) * 5);
            int foot = site.ground(x, z);
            int height = site.dice.whole(1, 4);
            Block stone = site.dice.chance(0.3) ? Blocks.TUFF : Content.fjordstone;
            for (int y = -1; y < height; y++) {
                site.set(x, foot + y, z, stone);
            }
            if (height > 1 && site.dice.chance(0.6)) {
                site.set(x, foot + height, z, slab(Content.fjordstoneBrickSlab, SlabType.BOTTOM));
            } else if (site.dice.chance(0.5)) {
                site.set(x, foot + height, z, Blocks.MOSS_CARPET);
            }
        }
    }

    /** A longship on its keel in the shallows, with the planks of one side half gone. */
    private static void wreck(Site site) {
        int half = 9;
        int torn = site.dice.chance(0.5) ? 1 : -1;
        for (int z = -half; z <= half; z++) {
            double along = (double) z / half;
            int width = (int) Math.round(3.2 * Math.sqrt(1 - along * along * 0.92));
            // The hull curves up towards both ends.
            int lift = (int) Math.round(3.4 * along * along * along * along);
            for (int x = -width; x <= width; x++) {
                site.support(x, -1, z, Blocks.GRAVEL);
                boolean side = Math.abs(x) == width;
                double gone = Integer.signum(x) == torn ? 0.42 : 0.1;
                if (!side) {
                    if (!site.dice.chance(0.1)) {
                        site.set(x, lift, z, x == 0 ? log(Blocks.SPRUCE_LOG, Direction.Axis.Z) : Blocks.SPRUCE_PLANKS.defaultBlockState());
                    }
                    continue;
                }
                for (int y = lift; y <= lift + 2; y++) {
                    if (!site.dice.chance(y == lift ? 0.05 : gone)) {
                        site.set(x, y, z, y == lift + 2 ? Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z)
                                : z % 3 == 0 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState());
                    }
                }
            }
        }
        // The two tall ends. The front one carries a dragon's head.
        for (int y = 3; y <= 7; y++) {
            site.set(0, y, half + (y > 5 ? 1 : 0), Blocks.DARK_OAK_LOG);
            if (y < 7) {
                site.set(0, y, -half - (y > 5 ? 1 : 0), Blocks.DARK_OAK_LOG);
            }
        }
        site.set(0, 8, half + 1, Blocks.DARK_OAK_PLANKS);
        site.set(0, 8, half + 2, stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH, Half.TOP));
        site.set(0, 9, half + 1, stairs(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, Half.BOTTOM));
        site.set(0, 7, -half - 1, stairs(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, Half.TOP));

        int mast = site.dice.whole(6, 9);
        for (int y = 1; y <= mast; y++) {
            site.set(0, y, 0, Blocks.STRIPPED_SPRUCE_LOG);
        }
        for (int x = -3; x <= 3; x++) {
            site.set(x, mast - 1, 1, Blocks.SPRUCE_FENCE);
            for (int y = mast - 2; y > mast - 5; y--) {
                if (Math.abs(x) < 3 && site.dice.chance(0.62 - 0.12 * (mast - 2 - y))) {
                    site.set(x, y, 1, ColorMc.wool(x % 2 == 0 ? DyeColor.RED : DyeColor.WHITE));
                }
            }
        }
        chest(site, 0, 1, -5, Direction.SOUTH, "wreck");
        barrel(site, 1, 1, 4, "smoke_signal");
        site.set(-1, 1, 4, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.EAST));
    }

    /** A round tower. Wind and weather have taken a bite out of the top. */
    private static void watchtower(Site site) {
        int height = site.dice.whole(11, 15);
        floor(site, 4, 9, Content.fjordstoneBricks, Content.fjordstone);
        double breach = site.dice.between(0, Math.PI * 2);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (!Site.inCircle(x, z, 3.7)) {
                    continue;
                }
                boolean wall = !Site.inCircle(x, z, 2.7);
                for (int y = 0; y < height; y++) {
                    if (wall) {
                        // The bite: lower towards one side.
                        double toBreach = StrictMath.cos(StrictMath.atan2(z, x) - breach);
                        boolean fallen = y > height - 4 && toBreach > 1.05 - 0.13 * (y - height + 5) && !site.dice.chance(0.12);
                        boolean window = (y == 5 || y == 9) && (x == 0 || z == 0);
                        if (!fallen && !window) {
                            site.set(x, y, z, bricks(site));
                        }
                    } else if (!site.get(x, y, z).isAir()) {
                        site.set(x, y, z, Blocks.AIR);
                    }
                }
                if (!wall) {
                    for (int y = 4; y < height - 1; y += 4) {
                        if (!(x == -2 && z == 0) && !site.dice.chance(0.08)) {
                            site.set(x, y - 1, z, slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
                        }
                    }
                }
            }
        }
        int top = (height - 2) / 4 * 4;
        for (int y = 0; y < top; y++) {
            site.set(-2, y, 0, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
            site.set(-3, y, 0, Content.fjordstoneBricks);
        }
        // The door.
        for (int y = 0; y < 2; y++) {
            site.set(3, y, 0, Blocks.AIR);
        }
        site.set(3, 2, 0, Content.fjordstoneBricks);
        for (int x = 4; x <= 5; x++) {
            int foot = Math.min(0, site.ground(x, 0));
            if (foot < 0 && foot > -4) {
                site.support(x, 3 - x, 0, Content.fjordstoneBricks);
            }
            site.clear(x, 0, 0, 3);
        }
        lantern(site, 0, 2, 0, true);
        site.set(0, 3, 0, Blocks.SPRUCE_PLANKS);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                site.set(x, top - 1, z, Blocks.SPRUCE_PLANKS);
            }
        }
        chest(site, 1, top, 1, Direction.WEST, "watchtower");
        barrel(site, 1, 0, -2, "smoke_signal");
        lantern(site, 0, top, -1, false);
    }

    /** Two holes in the sea floor. Bubbles from the wide one pull down, bubbles from the narrow one push up. */
    private static void maelstrom(Site site) {
        column(site, 0, 0, 2.3, Blocks.MAGMA_BLOCK, true);
        column(site, 8, 0, 1.2, Blocks.SOUL_SAND, false);
    }

    private static void column(Site site, int midX, int midZ, double radius, Block source, boolean down) {
        int reach = (int) Math.ceil(radius + 1.5);
        int floor = Integer.MAX_VALUE;
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                floor = Math.min(floor, site.ground(midX + x, midZ + z));
            }
        }
        BlockState bubbles = Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, down);
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                int ground = site.ground(midX + x, midZ + z);
                if (Site.inCircle(x, z, radius)) {
                    site.set(midX + x, floor - 2, midZ + z, Blocks.BASALT);
                    site.set(midX + x, floor - 1, midZ + z, source);
                    // The site of a maelstrom is the sea level, so the last block of water is at -1.
                    for (int y = floor; y < 0; y++) {
                        site.set(midX + x, y, midZ + z, bubbles);
                    }
                } else if (Site.inCircle(x, z, radius + 1.5)) {
                    int rim = ground + site.dice.whole(0, down ? 4 : 2);
                    for (int y = floor - 1; y <= rim; y++) {
                        site.set(midX + x, y, midZ + z, site.dice.chance(0.12) && down ? Blocks.MAGMA_BLOCK
                                : site.dice.chance(0.4) ? Blocks.SMOOTH_BASALT : Blocks.BASALT);
                    }
                    if (site.dice.chance(0.35)) {
                        site.set(midX + x, rim + 1, midZ + z, Content.lanternweed);
                    }
                }
            }
        }
    }

    /** The hall of someone who lived here before the water came. */
    private static void sunkenHall(Site site) {
        int half = 9;
        int floor = 0;
        for (int x = -4; x <= 4; x++) {
            for (int z = -half; z <= half; z++) {
                for (int y = floor; y < 8; y++) {
                    if (site.get(x, y, z).getFluidState().isEmpty()) {
                        site.set(x, y, z, Blocks.WATER);
                    }
                }
                site.support(x, floor - 2, z, Content.fathomstone);
                site.set(x, floor - 1, z, site.dice.chance(0.15) ? Blocks.GRAVEL : Content.fathomstoneBricks);
            }
        }
        for (int z = -half; z <= half; z++) {
            boolean end = Math.abs(z) == half;
            boolean pillar = z % 3 == 0;
            for (int side = -1; side <= 1; side += 2) {
                int wall = pillar ? 4 : site.dice.whole(1, 4);
                for (int y = floor; y < floor + wall; y++) {
                    site.set(side * 4, y, z, pillar ? Blocks.DARK_PRISMARINE : Content.fathomstoneBricks);
                }
                // What is left of the roof.
                boolean whole = pillar || site.dice.chance(0.35);
                for (int step = 0; step < 4 && whole; step++) {
                    if (pillar || site.dice.chance(0.8)) {
                        site.set(side * (4 - step), floor + 4 + step, z,
                                stairs(Content.fathomstoneBrickStairs, side > 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM));
                    }
                }
                if (pillar && !end) {
                    site.set(side * 2, floor, z, Content.fathomstoneBrickWall);
                    site.set(side * 2, floor + 1, z, Content.fathomstoneBrickWall);
                    site.set(side * 2, floor + 2, z, site.dice.chance(0.55) ? Blocks.SEA_LANTERN : Blocks.DARK_PRISMARINE);
                }
            }
            if (pillar) {
                site.set(0, floor + 7, z, slab(Content.fathomstoneBrickSlab, SlabType.TOP));
            }
            if (end) {
                for (int x = -3; x <= 3; x++) {
                    for (int y = floor; y < floor + 7 - Math.abs(x); y++) {
                        boolean door = z > 0 && Math.abs(x) <= 1 && y < floor + 3;
                        if (!door && !site.dice.chance(0.15)) {
                            site.set(x, y, z, Content.fathomstoneBricks);
                        }
                    }
                }
            }
        }
        // The high seat, with the treasure behind it.
        for (int x = -2; x <= 2; x++) {
            site.set(x, floor, -half + 1, Content.fathomstoneBricks);
            site.set(x, floor, -half + 2, x == 0 ? Content.fathomstoneBricks.defaultBlockState()
                    : stairs(Content.fathomstoneBrickStairs, Direction.NORTH, Half.BOTTOM));
        }
        site.set(0, floor + 1, -half + 2, stairs(Content.fathomstoneBrickStairs, Direction.NORTH, Half.BOTTOM));
        chest(site, 0, floor + 1, -half + 1, Direction.SOUTH, "sunken_hall");
        site.set(-2, floor + 1, -half + 1, Content.fathomiteOre);
        site.set(2, floor + 1, -half + 1, Content.fathomiteOre);
        site.set(0, floor, -1, Blocks.SPAWNER);
        Mc.spawnDrownedAt(site.level, site.at(0, floor, -1));
        for (int i = 0; i < 9; i++) {
            int x = site.dice.whole(-3, 3);
            int z = site.dice.whole(-half + 3, half + 2);
            int y = Math.abs(z) > half ? site.ground(x, z) : floor;
            if (!site.get(x, y, z).getFluidState().isEmpty() && site.get(x, y - 1, z).getFluidState().isEmpty()) {
                site.set(x, y, z, Content.lanternweed);
            }
        }
    }

    /** A cairn on the summit, on top of the best silver of the island. */
    private static void horn(Site site, Veins veins, Landmark landmark) {
        for (int i = 0; i < 5; i++) {
            veins.vein(landmark.x() + site.dice.whole(-2, 2), landmark.y() - site.dice.whole(2, 7), landmark.z() + site.dice.whole(-2, 2),
                    site.dice.whole(3, 5), Content.hornsilverOre, site.dice);
        }
        site.set(0, -1, 0, Content.fjordstone);
        site.set(0, 0, 0, Content.fjordstoneBrickWall);
        site.set(0, 1, 0, Content.fjordstoneBrickWall);
        lantern(site, 0, 2, 0, false);
    }
}
