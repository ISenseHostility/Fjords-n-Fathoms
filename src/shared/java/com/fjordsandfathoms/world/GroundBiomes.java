package com.fjordsandfathoms.world;

import com.fjordsandfathoms.terrain.Skerries;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;

/** Gives every place the biome that belongs to its {@link com.fjordsandfathoms.terrain.Ground}. {@link SkerriesBiomes} adds the parts that differ between versions. */
abstract class GroundBiomes extends BiomeSource {
    /** In the order of the kinds of ground. */
    protected final List<Holder<Biome>> biomes;
    private volatile Skerries land = new Skerries(0);

    protected GroundBiomes(List<Holder<Biome>> biomes) {
        this.biomes = biomes;
    }

    void follow(Skerries shape) {
        land = shape;
    }

    /** The game asks for biomes in steps of four blocks. */
    protected Holder<Biome> at(int quarterX, int quarterZ) {
        return biomes.get(land.column((quarterX << 2) + 2, (quarterZ << 2) + 2).ground().ordinal());
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return biomes.stream();
    }
}
