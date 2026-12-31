package com.fjordsandfathoms.forge;

import com.fjordsandfathoms.atlas.ChartSync;
import com.fjordsandfathoms.client.ClientHooks;
import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.platform.Platform;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

final class ForgePlatform implements Platform {
    private static final int NETWORK_VERSION = 1;

    private final SimpleChannel channel = ChannelBuilder.named(Mc.id("main")).networkProtocolVersion(NETWORK_VERSION).simpleChannel()
            .messageBuilder(ChartSync.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((sync, buf) -> sync.write(buf))
            .decoder(buf -> ChartSync.read(buf))
            .consumerMainThread((sync, context) -> ClientHooks.accept(sync))
            .add()
            .build();

    @Override
    public CreativeModeTab.Builder creativeTab() {
        return CreativeModeTab.builder();
    }

    @Override
    public void sendChart(ServerPlayer player, ChartSync sync) {
        channel.send(sync, PacketDistributor.PLAYER.with(player));
    }
}
