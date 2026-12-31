package com.fjordsandfathoms.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;

/** Thickens the game's fog inside a fog bank, and darkens the deep sea. */
public final class BankFog {
    private BankFog() {
    }

    /** Light fades with the depth of the sea. */
    public static void sink(FogData fog, ClientLevel level, double y) {
        float light = FogView.depthLight(level, y);
        if (light < 1) {
            float shade = FogView.waterShade(light, fog.color.x, fog.color.y, fog.color.z);
            fog.color.set(fog.color.x * shade, fog.color.y * shade, fog.color.z * shade, fog.color.w);
            fog.environmentalEnd *= FogView.depthSight(light);
            fog.skyEnd = Math.min(fog.skyEnd, fog.environmentalEnd);
            fog.cloudEnd = Math.min(fog.cloudEnd, fog.environmentalEnd);
        }
    }

    public static void apply(FogData fog, float partial) {
        if (FogView.isClear()) {
            return;
        }
        float[] color = FogView.tint(fog.color.x, fog.color.y, fog.color.z, partial);
        fog.color.set(color[0], color[1], color[2], fog.color.w);

        float end = Math.min(fog.environmentalEnd, fog.renderDistanceEnd);
        float limit = FogView.end(end, partial);
        if (limit < end) {
            fog.environmentalStart = Math.min(fog.environmentalStart, limit * 0.1F);
            fog.environmentalEnd = limit;
            fog.skyEnd = Math.min(fog.skyEnd, limit);
            fog.cloudEnd = Math.min(fog.cloudEnd, limit);
        }
    }
}
