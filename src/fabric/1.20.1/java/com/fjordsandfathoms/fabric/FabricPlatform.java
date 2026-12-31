package com.fjordsandfathoms.fabric;

import com.fjordsandfathoms.atlas.ChartSync;
import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.platform.Platform;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;

final class FabricPlatform implements Platform {
    static final String CHART_PACKET = "chart";

    /** Packets need no registration on the server side in this version. */
    void registerPackets() {
    }

    @Override
    public CreativeModeTab.Builder creativeTab() {
        return FabricItemGroup.builder();
    }

    @Override
    public void sendChart(ServerPlayer player, ChartSync sync) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        sync.write(buf);
        ServerPlayNetworking.send(player, Mc.id(CHART_PACKET), buf);
    }
}
