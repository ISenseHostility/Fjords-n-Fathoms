package com.fjordsandfathoms.mixin.client;

import com.fjordsandfathoms.client.BankFog;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Goes before other mods, because Sodium copies the fog at the same point and has to get the one with the fog bank in it. */
@Mixin(value = FogRenderer.class, priority = 900)
abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void fjordsAndFathoms$closeIn(Camera camera, int renderDistance, DeltaTracker time, float darken, ClientLevel level,
            boolean bossFog, CallbackInfoReturnable<FogData> info) {
        if (camera.getFogType() == FogType.NONE) {
            BankFog.apply(info.getReturnValue(), time.getGameTimeDeltaPartialTick(false));
        } else if (camera.getFogType() == FogType.WATER) {
            BankFog.sink(info.getReturnValue(), level, camera.position().y);
        }
    }
}
