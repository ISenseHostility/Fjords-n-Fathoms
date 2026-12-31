package com.fjordsandfathoms;

import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.platform.Platform;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Shared entry point. Each loader calls {@link #init} once, before registries are filled. */
public final class FjordsAndFathoms {
    public static final String ID = "fjords_and_fathoms";
    public static final Logger LOG = LoggerFactory.getLogger("Fjords & Fathoms");
    /** The dimension that this mod is about. */
    public static final ResourceKey<Level> SKERRIES = ResourceKey.create(Registries.DIMENSION, Mc.id("skerries"));

    private static Platform platform;

    private FjordsAndFathoms() {
    }

    public static void init(Platform loaderPlatform) {
        platform = loaderPlatform;
    }

    public static Platform platform() {
        return platform;
    }
}
