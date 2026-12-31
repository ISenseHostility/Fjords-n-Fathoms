package com.fjordsandfathoms.mixin;

import com.fjordsandfathoms.item.GearPerks;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Inject(method = "onClimbable", at = @At("RETURN"), cancellable = true)
    private void fjordsAndFathoms$climb(CallbackInfoReturnable<Boolean> info) {
        if (!info.getReturnValue() && GearPerks.climbs((LivingEntity) (Object) this)) {
            info.setReturnValue(true);
        }
    }

    @Inject(method = "calculateFallDamage", at = @At("RETURN"), cancellable = true)
    private void fjordsAndFathoms$soften(CallbackInfoReturnable<Integer> info) {
        int damage = info.getReturnValue();
        int softened = GearPerks.fallDamage((LivingEntity) (Object) this, damage);
        if (softened != damage) {
            info.setReturnValue(softened);
        }
    }

    @Inject(method = "decreaseAirSupply", at = @At("HEAD"), cancellable = true)
    private void fjordsAndFathoms$holdBreath(int air, CallbackInfoReturnable<Integer> info) {
        if (GearPerks.holdsBreath((LivingEntity) (Object) this)) {
            info.setReturnValue(air);
        }
    }
}
