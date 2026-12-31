package com.fjordsandfathoms.mixin;

import com.fjordsandfathoms.platform.Mc;
import com.mojang.serialization.Lifecycle;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * In single player Minecraft warns about experimental settings each time a world opens that has biomes or a dimension from
 * a mod. This vouches for the ones from here, together with {@link WorldDimensionsMixin}, and leaves those of others alone.
 */
@Mixin(MappedRegistry.class)
abstract class MappedRegistryMixin {
    @ModifyVariable(method = "register(Lnet/minecraft/resources/ResourceKey;Ljava/lang/Object;Lnet/minecraft/core/RegistrationInfo;)"
        + "Lnet/minecraft/core/Holder$Reference;", at = @At("HEAD"), argsOnly = true)
    private RegistrationInfo fjordsAndFathoms$vouch(RegistrationInfo info, ResourceKey<?> key) {
        return Mc.isOwn(key) ? new RegistrationInfo(info.knownPackInfo(), Lifecycle.stable()) : info;
    }
}
