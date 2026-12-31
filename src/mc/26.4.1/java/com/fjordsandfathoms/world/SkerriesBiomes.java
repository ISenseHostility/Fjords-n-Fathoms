package com.fjordsandfathoms.world;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
/** Which biome goes where in the Skerries. This copy is for 26.4.1. */
public final class SkerriesBiomes extends GroundBiomes {
    /** Lists one biome for each {@link com.fjordsandfathoms.terrain.Ground}, in that order. */
    public static final MapCodec<SkerriesBiomes> CODEC = Biome.CODEC.listOf().fieldOf("biomes")
            .xmap(SkerriesBiomes::new, source -> source.biomes);

    private SkerriesBiomes(List<Holder<Biome>> biomes) {
        super(biomes);
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    public NoiseBiomeResolver createResolver(Climate.Sampler climate) {
        return (x, y, z) -> at(x, z);
    }
}
