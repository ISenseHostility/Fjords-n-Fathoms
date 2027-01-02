package com.fjordsandfathoms;

import com.fjordsandfathoms.block.LanternweedBlock;
import com.fjordsandfathoms.block.RunestoneBlock;
import com.fjordsandfathoms.item.AirBladderItem;
import com.fjordsandfathoms.item.AntiqueMapItem;
import com.fjordsandfathoms.item.GearKind;
import com.fjordsandfathoms.item.GearSet;
import com.fjordsandfathoms.platform.BlockMc;
import com.fjordsandfathoms.platform.GearMc;
import com.fjordsandfathoms.platform.Mc;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Every block and item in the mod. The loader calls the register methods when each registry is open and passes in how to
 * add an entry to it.
 */
public final class Content {
    /** In the order of the creative tab. */
    private static final Map<String, Block> BLOCKS = new LinkedHashMap<>();
    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();
    private static final Map<GearSet, Map<GearKind, Item>> GEAR = new EnumMap<>(GearSet.class);

    public static Block fjordstone;
    public static Block fjordstoneBricks;
    public static Block fjordstoneBrickStairs;
    public static Block fjordstoneBrickSlab;
    public static Block fjordstoneBrickWall;
    public static Block fathomstone;
    public static Block fathomstoneBricks;
    public static Block fathomstoneBrickStairs;
    public static Block fathomstoneBrickSlab;
    public static Block fathomstoneBrickWall;
    public static Block hornsilverOre;
    public static Block hornsilverBlock;
    public static Block fathomiteOre;
    public static Block fathomiteBlock;
    public static Block runestone;
    public static Block heather;
    public static Block lanternweed;

    public static Item antiqueMap;
    public static Item airBladder;
    public static Item rawHornsilver;
    public static Item hornsilverIngot;
    public static Item fathomite;

    private Content() {
    }

    public static Item gear(GearSet set, GearKind kind) {
        return GEAR.get(set).get(kind);
    }

    public static void registerBlocks(BiConsumer<String, Block> registry) {
        BLOCKS.clear();
        fjordstone = add("fjordstone", new Block(fjordstone("fjordstone", 1.5F)));
        fjordstoneBricks = add("fjordstone_bricks", new Block(fjordstone("fjordstone_bricks", 1.5F)));
        fjordstoneBrickStairs = add("fjordstone_brick_stairs", new StairBlock(fjordstoneBricks.defaultBlockState(), fjordstone("fjordstone_brick_stairs", 1.5F)) {
        });
        fjordstoneBrickSlab = add("fjordstone_brick_slab", new SlabBlock(fjordstone("fjordstone_brick_slab", 1.5F)));
        fjordstoneBrickWall = add("fjordstone_brick_wall", new WallBlock(fjordstone("fjordstone_brick_wall", 1.5F).forceSolidOn()));
        fathomstone = add("fathomstone", new Block(fathomstone("fathomstone", 3)));
        fathomstoneBricks = add("fathomstone_bricks", new Block(fathomstone("fathomstone_bricks", 3)));
        fathomstoneBrickStairs = add("fathomstone_brick_stairs", new StairBlock(fathomstoneBricks.defaultBlockState(), fathomstone("fathomstone_brick_stairs", 3)) {
        });
        fathomstoneBrickSlab = add("fathomstone_brick_slab", new SlabBlock(fathomstone("fathomstone_brick_slab", 3)));
        fathomstoneBrickWall = add("fathomstone_brick_wall", new WallBlock(fathomstone("fathomstone_brick_wall", 3).forceSolidOn()));
        hornsilverOre = add("hornsilver_ore", new Block(fjordstone("hornsilver_ore", 3)));
        hornsilverBlock = add("hornsilver_block", new Block(BlockMc.metalSound(Mc.blockProperties("hornsilver_block"))
                .mapColor(MapColor.METAL).requiresCorrectToolForDrops().strength(5, 6)));
        fathomiteOre = add("fathomite_ore", Mc.gemOre(fathomstone("fathomite_ore", 4).lightLevel(state -> 6)));
        fathomiteBlock = add("fathomite_block", new Block(BlockMc.gemSound(Mc.blockProperties("fathomite_block"))
                .mapColor(MapColor.WARPED_WART_BLOCK).requiresCorrectToolForDrops().strength(5, 6).lightLevel(state -> 10)));
        runestone = add("runestone", new RunestoneBlock(fjordstone("runestone", -1).strength(-1, 3600000).lightLevel(state -> 7)));
        heather = add("heather", Mc.flower(BlockMc.breaksWhenPushed(BlockMc.grassSound(Mc.noCollision(Mc.blockProperties("heather"))))
                .mapColor(MapColor.PLANT).instabreak().offsetType(BlockBehaviour.OffsetType.XZ)));
        lanternweed = add("lanternweed", new LanternweedBlock(BlockMc.breaksWhenPushed(BlockMc.wetGrassSound(Mc.noCollision(Mc.blockProperties("lanternweed"))))
                .mapColor(MapColor.WATER).instabreak().lightLevel(state -> 9)));
        BLOCKS.forEach(registry);
    }

    private static Block add(String name, Block block) {
        BLOCKS.put(name, block);
        return block;
    }

    private static BlockBehaviour.Properties fjordstone(String name, float hardness) {
        return Mc.blockProperties(name).mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(hardness, 6);
    }

    private static BlockBehaviour.Properties fathomstone(String name, float hardness) {
        return BlockMc.deepSound(Mc.blockProperties(name)).mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(hardness, 6);
    }

    public static void registerItems(BiConsumer<String, Item> registry) {
        ITEMS.clear();
        antiqueMap = add("antique_map", new AntiqueMapItem(Mc.explain(Mc.itemProperties("antique_map"), "antique_map").stacksTo(1)));
        airBladder = add("air_bladder", new AirBladderItem(Mc.explain(Mc.itemProperties("air_bladder"), "air_bladder").durability(AirBladderItem.BREATHS)));
        rawHornsilver = add("raw_hornsilver", new Item(Mc.itemProperties("raw_hornsilver")));
        hornsilverIngot = add("hornsilver_ingot", new Item(Mc.itemProperties("hornsilver_ingot")));
        fathomite = add("fathomite", new Item(Mc.itemProperties("fathomite")));
        for (GearSet set : GearSet.values()) {
            Map<GearKind, Item> pieces = new EnumMap<>(GearKind.class);
            for (GearKind kind : GearKind.values()) {
                if (!Mc.has(kind)) {
                    continue;
                }
                String name = set.key() + "_" + kind.key();
                pieces.put(kind, add(name, GearMc.create(set, kind, name)));
            }
            GEAR.put(set, pieces);
        }
        BLOCKS.forEach((name, block) -> add(name, new BlockItem(block, Mc.blockItemProperties(name))));
        ITEMS.forEach(registry);
    }

    private static Item add(String name, Item item) {
        ITEMS.put(name, item);
        return item;
    }

    public static void registerTabs(BiConsumer<String, CreativeModeTab> registry) {
        registry.accept("fjords_and_fathoms", FjordsAndFathoms.platform().creativeTab()
                .title(Component.translatable("itemGroup.fjords_and_fathoms"))
                .icon(() -> new ItemStack(antiqueMap))
                .displayItems((parameters, output) -> {
                    for (Item item : ITEMS.values()) {
                        output.accept(item);
                    }
                })
                .build());
    }
}
