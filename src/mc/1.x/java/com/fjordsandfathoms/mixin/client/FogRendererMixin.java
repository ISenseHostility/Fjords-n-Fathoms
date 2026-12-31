package com.fjordsandfathoms.mixin.client;

import com.fjordsandfathoms.client.FogView;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
    @Shadow
    private static float fogRed;
    @Shadow
    private static float fogGreen;
    @Shadow
    private static float fogBlue;

    @Inject(method = "setupColor", at = @At("TAIL"))
    private static void fjordsAndFathoms$tint(Camera camera, float partial, ClientLevel level, int renderDistance, float darken, CallbackInfo info) {
        if (camera.getFluidInCamera() == FogType.WATER) {
            float light = FogView.depthLight(level, camera.getPosition().y);
            if (light == 1) {
                return;
            }
            float shade = FogView.waterShade(light, fogRed, fogGreen, fogBlue);
            fogRed *= shade;
            fogGreen *= shade;
            fogBlue *= shade;
            RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0);
            return;
        }
        if (FogView.isClear() || camera.getFluidInCamera() != FogType.NONE) {
            return;
        }
        float[] color = FogView.tint(fogRed, fogGreen, fogBlue, partial);
        fogRed = color[0];
        fogGreen = color[1];
        fogBlue = color[2];
        RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0);
    }

    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void fjordsAndFathoms$closeIn(Camera camera, FogRenderer.FogMode mode, float farPlane, boolean thick, float partial, CallbackInfo info) {
        ClientLevel level = Minecraft.getInstance().level;
        if (camera.getFluidInCamera() == FogType.WATER && level != null) {
            RenderSystem.setShaderFogEnd(RenderSystem.getShaderFogEnd() * FogView.depthSight(FogView.depthLight(level, camera.getPosition().y)));
            return;
        }
        if (FogView.isClear() || camera.getFluidInCamera() != FogType.NONE) {
            return;
        }
        float end = RenderSystem.getShaderFogEnd();
        float limit = FogView.end(end, partial);
        if (limit < end) {
            RenderSystem.setShaderFogStart(mode == FogRenderer.FogMode.FOG_SKY ? 0 : Math.min(RenderSystem.getShaderFogStart(), limit * 0.1F));
            RenderSystem.setShaderFogEnd(limit);
            RenderSystem.setShaderFogShape(FogShape.SPHERE);
        }
    }
}
