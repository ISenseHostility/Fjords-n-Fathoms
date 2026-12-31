package com.fjordsandfathoms.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** An item that does something when used. This copy is for 26.1 and later. */
abstract class UsableItem extends Item {
    protected UsableItem(Properties properties) {
        super(properties);
    }

    /** @return whether anything happened */
    protected abstract boolean use(Level level, Player player, ItemStack stack);

    @Override
    public final InteractionResult use(Level level, Player player, InteractionHand hand) {
        return use(level, player, player.getItemInHand(hand)) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }
}
