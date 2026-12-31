package com.fjordsandfathoms.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** An item that does something when used. This copy is for 1.21.1. */
abstract class UsableItem extends Item {
    protected UsableItem(Properties properties) {
        super(properties);
    }

    /** @return whether anything happened */
    protected abstract boolean use(Level level, Player player, ItemStack stack);

    @Override
    public final InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return use(level, player, stack) ? InteractionResultHolder.sidedSuccess(stack, level.isClientSide()) : InteractionResultHolder.pass(stack);
    }
}
