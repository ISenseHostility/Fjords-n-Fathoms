package com.fjordsandfathoms.platform;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;

/** Asks for biomes in places that are not generated yet. This copy is for 1.20.1 to 26.3. */
public final class BiomeMc {
    private BiomeMc() {
    }

    public static boolean isOcean(ServerLevel level, int x, int z) {
        Holder<Biome> biome = level.getUncachedNoiseBiome(x >> 2, level.getSeaLevel() >> 2, z >> 2);
        return biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN);
    }
}
