package com.fjordsandfathoms.item;

import com.fjordsandfathoms.FjordsAndFathoms;
import com.fjordsandfathoms.atlas.Navigator;
import com.fjordsandfathoms.client.ClientHooks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** In the Overworld it points to a fog bank. Beyond that fog bank it is an atlas that draws itself. */
public final class AntiqueMapItem extends UsableItem {
    public AntiqueMapItem(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean use(Level level, Player player, ItemStack stack) {
        if (player instanceof ServerPlayer reader) {
            Navigator.useMap(reader);
        } else if (level.dimension() == FjordsAndFathoms.SKERRIES) {
            ClientHooks.openAtlas();
        }
        return true;
    }
}
