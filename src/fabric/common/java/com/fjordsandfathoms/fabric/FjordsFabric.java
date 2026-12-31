package com.fjordsandfathoms.fabric;

import com.fjordsandfathoms.Content;
import com.fjordsandfathoms.FjordsAndFathoms;
import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.world.SkerriesBiomes;
import com.fjordsandfathoms.world.SkerriesGenerator;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class FjordsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        FabricPlatform platform = new FabricPlatform();
        FjordsAndFathoms.init(platform);
        platform.registerPackets();
        Content.registerBlocks((name, block) -> Registry.register(BuiltInRegistries.BLOCK, Mc.id(name), block));
        Content.registerItems((name, item) -> Registry.register(BuiltInRegistries.ITEM, Mc.id(name), item));
        Registry.register(BuiltInRegistries.BIOME_SOURCE, Mc.id("skerries"), SkerriesBiomes.CODEC);
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Mc.id("skerries"), SkerriesGenerator.CODEC);
        Content.registerTabs((name, tab) -> Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Mc.id(name), tab));
    }
}
