package com.fjordsandfathoms.client;

import net.minecraft.client.multiplayer.ClientLevel;

/** Asks how bright the day is. This copy is for 1.20.1 and 1.21.1. */
final class LightMc {
    private LightMc() {
    }

    /** 0 at midnight, 1 at noon. */
    static float daylight(ClientLevel level) {
        return (level.getSkyDarken(1) - 0.2F) / 0.8F;
    }
}
