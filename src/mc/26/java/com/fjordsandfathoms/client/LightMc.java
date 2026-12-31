package com.fjordsandfathoms.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.attribute.EnvironmentAttributes;

/** Asks how bright the day is. This copy is for 26.1 and later. */
final class LightMc {
    private LightMc() {
    }

    /** 0 at midnight, 1 at noon. */
    static float daylight(ClientLevel level) {
        return level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL) / 15;
    }
}
