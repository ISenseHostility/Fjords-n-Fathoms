package com.fjordsandfathoms.forge;

import com.fjordsandfathoms.Content;
import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.world.SkerriesBiomes;
import com.fjordsandfathoms.world.SkerriesGenerator;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.registries.RegisterEvent;

/** Adds the mod's content when Forge opens each registry. */
final class ForgeContent {
    private ForgeContent() {
    }

    static void register(RegisterEvent event) {
        fill(event, Registries.BLOCK, Content::registerBlocks);
        fill(event, Registries.ITEM, Content::registerItems);
        event.register(Registries.BIOME_SOURCE, helper -> helper.register(Mc.id("skerries"), SkerriesBiomes.CODEC));
        event.register(Registries.CHUNK_GENERATOR, helper -> helper.register(Mc.id("skerries"), SkerriesGenerator.CODEC));
        fill(event, Registries.CREATIVE_MODE_TAB, Content::registerTabs);
    }

    private static <T> void fill(RegisterEvent event, ResourceKey<Registry<T>> registry, Consumer<BiConsumer<String, T>> content) {
        event.register(registry, helper -> content.accept((name, entry) -> helper.register(Mc.id(name), entry)));
    }
}
