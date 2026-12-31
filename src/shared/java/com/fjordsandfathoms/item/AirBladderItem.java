package com.fjordsandfathoms.item;

import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.platform.Sounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Holds a few deep breaths. It fills itself again while its owner is out of the water. */
public final class AirBladderItem extends UsableItem {
    public static final int BREATHS = 8;
    /** Air for ten seconds. */
    private static final int BREATH_TICKS = 200;

    public AirBladderItem(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean use(Level level, Player player, ItemStack stack) {
        if (!player.isUnderWater() || stack.getDamageValue() >= BREATHS || player.getAirSupply() > player.getMaxAirSupply() - 20) {
            return false;
        }
        player.getCooldowns().addCooldown(Mc.cooldownKey(stack), 15);
        player.setAirSupply(Math.min(player.getMaxAirSupply(), player.getAirSupply() + BREATH_TICKS));
        if (player instanceof ServerPlayer diver) {
            if (!diver.getAbilities().instabuild) {
                stack.setDamageValue(stack.getDamageValue() + 1);
            }
            Sounds.breath(diver);
        }
        return true;
    }

    /** Called once a second for every bladder in the inventory of someone who can breathe. */
    public static void refill(ItemStack stack) {
        if (stack.getDamageValue() > 0) {
            stack.setDamageValue(stack.getDamageValue() - 1);
        }
    }
}
