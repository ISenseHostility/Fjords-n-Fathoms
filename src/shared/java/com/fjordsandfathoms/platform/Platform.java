package com.fjordsandfathoms.platform;

import com.fjordsandfathoms.atlas.ChartSync;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;

/** The few things that differ between Fabric, Forge and NeoForge at runtime. */
public interface Platform {
    CreativeModeTab.Builder creativeTab();

    void sendChart(ServerPlayer player, ChartSync sync);
}
