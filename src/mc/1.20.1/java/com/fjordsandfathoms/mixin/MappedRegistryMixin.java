package com.fjordsandfathoms.mixin;

import com.fjordsandfathoms.platform.Mc;
import com.mojang.serialization.Lifecycle;
import net.minecraft.core.MappedRegistry;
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
    @ModifyVariable(method = "register(Lnet/minecraft/resources/ResourceKey;Ljava/lang/Object;Lcom/mojang/serialization/Lifecycle;)"
        + "Lnet/minecraft/core/Holder$Reference;", at = @At("HEAD"), argsOnly = true)
    private Lifecycle fjordsAndFathoms$vouch(Lifecycle stability, ResourceKey<?> key) {
        return Mc.isOwn(key) ? Lifecycle.stable() : stability;
    }
}
