package com.fjordsandfathoms.platform;

import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.PushReaction;

/** Block settings that changed between Minecraft versions. This copy is for 26.4.1. */
public final class BlockMc {
    private BlockMc() {
    }

    public static Properties deepSound(Properties properties) {
        return properties.sound(BlockSoundSets.DEEPSLATE);
    }

    public static Properties metalSound(Properties properties) {
        return properties.sound(BlockSoundSets.METAL);
    }

    public static Properties gemSound(Properties properties) {
        return properties.sound(BlockSoundSets.AMETHYST_BLOCK);
    }

    public static Properties grassSound(Properties properties) {
        return properties.sound(BlockSoundSets.GRASS);
    }

    public static Properties wetGrassSound(Properties properties) {
        return properties.sound(BlockSoundSets.WET_GRASS);
    }

    public static Properties breaksWhenPushed(Properties properties) {
        return properties.pushReaction(PushReaction.POPPED);
    }
}
