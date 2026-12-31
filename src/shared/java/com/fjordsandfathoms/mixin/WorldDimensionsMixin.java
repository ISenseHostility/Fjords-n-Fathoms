package com.fjordsandfathoms.mixin;

import com.fjordsandfathoms.FjordsAndFathoms;
import com.fjordsandfathoms.platform.Mc;
import com.mojang.serialization.Lifecycle;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vouches for the Skerries, like {@link MappedRegistryMixin} does for its biomes. */
@Mixin(WorldDimensions.class)
abstract class WorldDimensionsMixin {
    @Inject(method = "checkStability", at = @At("HEAD"), cancellable = true)
    private static void fjordsAndFathoms$vouch(ResourceKey<LevelStem> key, LevelStem stem, CallbackInfoReturnable<Lifecycle> stability) {
        if (Mc.isOwn(key)) {
            stability.setReturnValue(Lifecycle.stable());
        }
    }

    /**
     * More dimensions than Minecraft has itself are an experiment too, whatever they are. If another mod changes the same
     * place the warning is back, which is better than a crash.
     */
    @Redirect(method = "bake", at = @At(value = "INVOKE", target = "Ljava/util/List;size()I"), require = 0)
    private int fjordsAndFathoms$countOthers(List<?> all, Registry<LevelStem> added) {
        boolean skerries = added.registryKeySet().contains(Registries.levelToLevelStem(FjordsAndFathoms.SKERRIES));
        return all.size() - (skerries ? 1 : 0);
    }
}
