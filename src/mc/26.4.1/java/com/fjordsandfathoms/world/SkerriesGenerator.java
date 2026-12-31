package com.fjordsandfathoms.world;

import com.mojang.serialization.MapCodec;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/** The world generator of the Skerries. This copy is for 26.4.1. */
public final class SkerriesGenerator extends SkerriesTerrain {
    public static final MapCodec<SkerriesGenerator> CODEC = SkerriesBiomes.CODEC.codec().fieldOf("biome_source")
            .xmap(SkerriesGenerator::new, generator -> (SkerriesBiomes) generator.grounds);

    private SkerriesGenerator(SkerriesBiomes biomes) {
        super(biomes);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState random, StructureManager structures,
            WorldGenRegion region, Set<Holder<Biome>> biomes) {
        return CompletableFuture.supplyAsync(() -> fill(chunk), Util.backgroundExecutor());
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        ChunkPos chunk = region.getCenter();
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        random.setDecorationSeed(region.getSeed(), chunk.getMinBlockX(), chunk.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(region, chunk.getWorldPosition().atY(region.getMaxY()), chunk, random);
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        BlockState[] blocks = column(x, z);
        NoiseColumn column = new NoiseColumn(getMinY(), blocks.length);
        for (int i = 0; i < blocks.length; i++) {
            if (!blocks[i].getFluidState().isEmpty()) {
                column.setFluid(i, blocks[i]);
            } else if (!blocks[i].isAir()) {
                column.setSolid(i);
            }
        }
        return column;
    }

    @Override
    public void addDebugScreenInfo(BiConsumer<String, String> lines, RandomState random, BlockPos pos, SamplerContext context) {
    }
}
