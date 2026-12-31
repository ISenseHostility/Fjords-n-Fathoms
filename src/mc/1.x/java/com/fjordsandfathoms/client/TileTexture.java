package com.fjordsandfathoms.client;

import com.fjordsandfathoms.platform.Mc;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** A drawn region of the atlas on the graphics card. This copy is for 1.20.1 and 1.21.1. */
final class TileTexture {
    private final ResourceLocation id;
    private final DynamicTexture texture = new DynamicTexture(MapPainter.SIZE, MapPainter.SIZE, false);

    TileTexture(int regionX, int regionZ) {
        id = Mc.id("atlas/" + regionX + "_" + regionZ);
        Minecraft.getInstance().getTextureManager().register(id, texture);
    }

    ResourceLocation id() {
        return id;
    }

    void upload(int[] pixels) {
        NativeImage image = texture.getPixels();
        for (int i = 0; i < pixels.length; i++) {
            int color = pixels[i];
            // Red and blue are the other way around here.
            image.setPixelRGBA(i % MapPainter.SIZE, i / MapPainter.SIZE, color & 0xFF00FF00 | color >> 16 & 0xFF | (color & 0xFF) << 16);
        }
        texture.upload();
    }

    void close() {
        Minecraft.getInstance().getTextureManager().release(id);
    }
}
