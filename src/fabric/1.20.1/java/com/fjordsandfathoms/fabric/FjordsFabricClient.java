package com.fjordsandfathoms.fabric;

import com.fjordsandfathoms.Content;
import com.fjordsandfathoms.atlas.ChartSync;
import com.fjordsandfathoms.client.ClientHooks;
import com.fjordsandfathoms.platform.Mc;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.renderer.RenderType;

public final class FjordsFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), Content.heather, Content.lanternweed);
        ClientPlayNetworking.registerGlobalReceiver(Mc.id(FabricPlatform.CHART_PACKET), (client, handler, buf, sender) -> {
            ChartSync sync = ChartSync.read(buf);
            client.execute(() -> ClientHooks.accept(sync));
        });
    }
}
