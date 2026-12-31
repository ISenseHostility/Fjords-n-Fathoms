package com.fjordsandfathoms.fabric;

import com.fjordsandfathoms.atlas.ChartPayload;
import com.fjordsandfathoms.atlas.ChartSync;
import com.fjordsandfathoms.platform.Platform;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;

final class FabricPlatform implements Platform {
    void registerPackets() {
        PayloadTypeRegistry.playS2C().register(ChartPayload.TYPE, ChartPayload.CODEC);
    }

    @Override
    public CreativeModeTab.Builder creativeTab() {
        return FabricItemGroup.builder();
    }

    @Override
    public void sendChart(ServerPlayer player, ChartSync sync) {
        ServerPlayNetworking.send(player, new ChartPayload(sync));
    }
}
