package com.fjordsandfathoms.world;

import com.fjordsandfathoms.terrain.Skerries;
import com.fjordsandfathoms.terrain.Terrain;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/** The part of the world generator that is the same in every Minecraft version. {@link SkerriesGenerator} adds the rest. */
abstract class SkerriesTerrain extends ChunkGenerator {
    protected final GroundBiomes grounds;
    private volatile ChunkShaper shaper = new ChunkShaper(Terrain.of(0));

    protected SkerriesTerrain(GroundBiomes grounds) {
        super(grounds);
        this.grounds = grounds;
    }

    /** The number that decides the shape of the dimension. Clients are told this one, so it must not give the world seed away. */
    public static long terrainSeed(long worldSeed) {
        return BiomeManager.obfuscateSeed(worldSeed);
    }

    /** The game calls this once for each world, before it generates anything. Nothing else here is ever told the seed. */
    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structures, RandomState random, long worldSeed) {
        Terrain terrain = Terrain.of(terrainSeed(worldSeed));
        shaper = new ChunkShaper(terrain);
        grounds.follow(terrain.land());
        return super.createState(structures, random, worldSeed);
    }

    protected ChunkAccess fill(ChunkAccess chunk) {
        shaper.fill(chunk);
        return chunk;
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        super.applyBiomeDecoration(level, chunk, structures);
        shaper.decorate(level, chunk);
    }

    @Override
    public int getGenDepth() {
        return Skerries.MAX_Y - Skerries.MIN_Y;
    }

    @Override
    public int getSeaLevel() {
        return Skerries.SEA_LEVEL;
    }

    @Override
    public int getMinY() {
        return Skerries.MIN_Y;
    }

    /** Part of the game's own generator class up to 26.3. */
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        int ground = shaper.terrain().land().height(x, z);
        boolean waterCounts = type != Heightmap.Types.OCEAN_FLOOR && type != Heightmap.Types.OCEAN_FLOOR_WG;
        return waterCounts ? Math.max(ground, Skerries.SEA_LEVEL) : ground;
    }

    protected BlockState[] column(int x, int z) {
        return shaper.column(x, z);
    }
}
