package com.fjordsandfathoms.mixin;

import com.fjordsandfathoms.ServerHooks;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
    @Inject(method = "tickChildren", at = @At("TAIL"))
    private void fjordsAndFathoms$tick(CallbackInfo info) {
        ServerHooks.tick((MinecraftServer) (Object) this);
    }

    @Inject(method = "stopServer", at = @At("TAIL"))
    private void fjordsAndFathoms$stopped(CallbackInfo info) {
        ServerHooks.stopped();
    }
}
