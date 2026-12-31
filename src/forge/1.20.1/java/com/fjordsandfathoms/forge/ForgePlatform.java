package com.fjordsandfathoms.forge;

import com.fjordsandfathoms.atlas.ChartSync;
import com.fjordsandfathoms.client.ClientHooks;
import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.platform.Platform;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

final class ForgePlatform implements Platform {
    private static final String NETWORK_VERSION = "1";

    private final SimpleChannel channel = NetworkRegistry.newSimpleChannel(
            Mc.id("main"), () -> NETWORK_VERSION, NETWORK_VERSION::equals, NETWORK_VERSION::equals);

    ForgePlatform() {
        channel.registerMessage(0, ChartSync.class, ChartSync::write, ChartSync::read, (sync, context) -> {
            context.get().enqueueWork(() -> ClientHooks.accept(sync));
            context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    @Override
    public CreativeModeTab.Builder creativeTab() {
        return CreativeModeTab.builder();
    }

    @Override
    public void sendChart(ServerPlayer player, ChartSync sync) {
        channel.send(PacketDistributor.PLAYER.with(() -> player), sync);
    }
}
