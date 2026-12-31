package com.fjordsandfathoms.neoforge;

import com.fjordsandfathoms.Content;
import com.fjordsandfathoms.FjordsAndFathoms;
import com.fjordsandfathoms.atlas.ChartPayload;
import com.fjordsandfathoms.atlas.ChartSync;
import com.fjordsandfathoms.client.ClientHooks;
import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.platform.Platform;
import com.fjordsandfathoms.world.SkerriesBiomes;
import com.fjordsandfathoms.world.SkerriesGenerator;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(FjordsAndFathoms.ID)
public final class FjordsNeoForge implements Platform {
    private static final String NETWORK_VERSION = "1";

    public FjordsNeoForge(IEventBus modBus) {
        FjordsAndFathoms.init(this);
        modBus.addListener(FjordsNeoForge::registerContent);
        modBus.addListener(FjordsNeoForge::registerPackets);
    }

    private static void registerContent(RegisterEvent event) {
        fill(event, Registries.BLOCK, Content::registerBlocks);
        fill(event, Registries.ITEM, Content::registerItems);
        event.register(Registries.BIOME_SOURCE, helper -> helper.register(Mc.id("skerries"), SkerriesBiomes.CODEC));
        event.register(Registries.CHUNK_GENERATOR, helper -> helper.register(Mc.id("skerries"), SkerriesGenerator.CODEC));
        fill(event, Registries.CREATIVE_MODE_TAB, Content::registerTabs);
    }

    private static <T> void fill(RegisterEvent event, ResourceKey<Registry<T>> registry, Consumer<BiConsumer<String, T>> content) {
        event.register(registry, helper -> content.accept((name, entry) -> helper.register(Mc.id(name), entry)));
    }

    private static void registerPackets(RegisterPayloadHandlersEvent event) {
        event.registrar(NETWORK_VERSION).playToClient(ChartPayload.TYPE, ChartPayload.CODEC,
                (payload, context) -> ClientHooks.accept(payload.sync()));
    }

    @Override
    public CreativeModeTab.Builder creativeTab() {
        return CreativeModeTab.builder();
    }

    @Override
    public void sendChart(ServerPlayer player, ChartSync sync) {
        PacketDistributor.sendToPlayer(player, new ChartPayload(sync));
    }
}
