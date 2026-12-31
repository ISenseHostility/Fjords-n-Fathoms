package com.fjordsandfathoms.client;

import com.fjordsandfathoms.platform.Mc;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** A drawn region of the atlas on the graphics card. This copy is for 26.4 and later. */
final class TileTexture {
    private final Identifier id;
    private final TextureResources resources;

    TileTexture(int regionX, int regionZ) {
        id = Mc.id("atlas/" + regionX + "_" + regionZ);
        GpuDevice device = RenderSystem.getDevice();
        GpuTexture texture = device.createTexture(() -> "Atlas", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM,
                MapPainter.SIZE, MapPainter.SIZE, 1, 1);
        resources = new TextureResources(texture, device.createTextureView(texture), RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST));
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(resources));
    }

    Identifier id() {
        return id;
    }

    void upload(int[] pixels) {
        try (NativeImage image = new NativeImage(MapPainter.SIZE, MapPainter.SIZE, false)) {
            for (int i = 0; i < pixels.length; i++) {
                image.setPixel(i % MapPainter.SIZE, i / MapPainter.SIZE, pixels[i]);
            }
            image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), resources.texture());
        }
    }

    void close() {
        Minecraft.getInstance().getTextureManager().release(id);
        resources.close();
    }
}
