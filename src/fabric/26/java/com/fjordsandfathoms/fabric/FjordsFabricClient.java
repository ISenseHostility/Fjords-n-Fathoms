package com.fjordsandfathoms.fabric;

import com.fjordsandfathoms.atlas.ChartPayload;
import com.fjordsandfathoms.client.ClientHooks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class FjordsFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(ChartPayload.TYPE, (payload, context) -> ClientHooks.accept(payload.sync()));
    }
}
