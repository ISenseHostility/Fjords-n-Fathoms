package com.fjordsandfathoms.world;

import com.fjordsandfathoms.Content;
import com.fjordsandfathoms.terrain.Landmark;
import com.fjordsandfathoms.terrain.Material;
import com.fjordsandfathoms.terrain.Skerries;
import com.fjordsandfathoms.terrain.Strata;
import com.fjordsandfathoms.terrain.Terrain;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

/** Puts the blocks into new chunks. */
final class ChunkShaper {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private final Terrain terrain;

    ChunkShaper(Terrain terrain) {
        this.terrain = terrain;
    }

    Terrain terrain() {
        return terrain;
    }

    private static BlockState block(Material material) {
        return Palette.STATES.get(material);
    }

    /** Filled on first use, because the game creates generators before mods have added their blocks. */
    private static final class Palette {
        private static final Map<Material, BlockState> STATES = new EnumMap<>(Material.class);

        static {
            for (Material material : Material.values()) {
                STATES.put(material, blockFor(material).defaultBlockState());
            }
        }
    }

    private static Block blockFor(Material material) {
        return switch (material) {
            case WATER -> Blocks.WATER;
            case BEDROCK -> Blocks.BEDROCK;
            case FATHOMSTONE -> Content.fathomstone;
            case FJORDSTONE -> Content.fjordstone;
            case ANDESITE -> Blocks.ANDESITE;
            case TUFF -> Blocks.TUFF;
            case CALCITE -> Blocks.CALCITE;
            case GRAVEL -> Blocks.GRAVEL;
            case SAND -> Blocks.SAND;
            case CLAY -> Blocks.CLAY;
            case MUD -> Blocks.MUD;
            case DIRT -> Blocks.DIRT;
            case GRASS -> Blocks.GRASS_BLOCK;
            case MOSS -> Blocks.MOSS_BLOCK;
            case SNOW -> Blocks.SNOW_BLOCK;
        };
    }

    void fill(ChunkAccess chunk) {
        int startX = chunk.getPos().getMinBlockX();
        int startZ = chunk.getPos().getMinBlockZ();
        Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        LevelChunkSection[] sections = chunk.getSections();
        Material[] column = new Material[Strata.HEIGHT];
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int top = terrain.strata().fill(startX + x, startZ + z, column);
                for (int i = 0; i < column.length && column[i] != null; i++) {
                    sections[i >> 4].setBlockState(x, i & 15, z, block(column[i]), false);
                }
                floor.update(x, top - 1, z, block(column[top - 1 - Skerries.MIN_Y]));
                int visible = Math.max(top, Skerries.SEA_LEVEL) - 1;
                surface.update(x, visible, z, block(column[visible - Skerries.MIN_Y]));
            }
        }
    }

    /** One column of blocks from the bottom up, for places that are not generated yet. */
    BlockState[] column(int x, int z) {
        Material[] column = new Material[Strata.HEIGHT];
        terrain.strata().fill(x, z, column);
        BlockState[] states = new BlockState[column.length];
        for (int i = 0; i < column.length; i++) {
            states[i] = column[i] == null ? AIR : block(column[i]);
        }
        return states;
    }

    /** Runs once the chunks around this one are filled too, so it may place blocks up to 16 blocks outside. */
    void decorate(WorldGenLevel level, ChunkAccess chunk) {
        int chunkX = chunk.getPos().getMinBlockX() >> 4;
        int chunkZ = chunk.getPos().getMinBlockZ() >> 4;
        new Veins(level, terrain).place(chunkX, chunkZ);
        for (Landmark landmark : terrain.landmarks().inChunk(chunkX, chunkZ)) {
            LandmarkBuilder.build(level, terrain, landmark);
        }
        new Greenery(level, terrain).place(chunkX, chunkZ);
    }
}
