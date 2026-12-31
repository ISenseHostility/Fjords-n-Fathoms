package com.fjordsandfathoms.platform;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.PushReaction;

/** Block settings that changed between Minecraft versions. This copy is for 1.20.1 to 26.2. */
public final class BlockMc {
    private BlockMc() {
    }

    public static Properties deepSound(Properties properties) {
        return properties.sound(SoundType.DEEPSLATE);
    }

    public static Properties metalSound(Properties properties) {
        return properties.sound(SoundType.METAL);
    }

    public static Properties gemSound(Properties properties) {
        return properties.sound(SoundType.AMETHYST);
    }

    public static Properties grassSound(Properties properties) {
        return properties.sound(SoundType.GRASS);
    }

    public static Properties wetGrassSound(Properties properties) {
        return properties.sound(SoundType.WET_GRASS);
    }

    public static Properties breaksWhenPushed(Properties properties) {
        return properties.pushReaction(PushReaction.DESTROY);
    }
}
