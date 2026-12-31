package com.fjordsandfathoms.item;

import com.fjordsandfathoms.platform.Mc;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** An item that does something when used. This copy is for 1.20.1. */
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

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.addAll(Mc.explanation(BuiltInRegistries.ITEM.getKey(this).getPath()));
    }
}
