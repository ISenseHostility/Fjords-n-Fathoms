package com.fjordsandfathoms.client;

import com.fjordsandfathoms.platform.Mc;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** A drawn region of the atlas on the graphics card. This copy is for 26.1 to 26.3. */
final class TileTexture {
    private final Identifier id;
    private final DynamicTexture texture = new DynamicTexture("Atlas", MapPainter.SIZE, MapPainter.SIZE, false);

    TileTexture(int regionX, int regionZ) {
        id = Mc.id("atlas/" + regionX + "_" + regionZ);
        Minecraft.getInstance().getTextureManager().register(id, texture);
    }

    Identifier id() {
        return id;
    }

    void upload(int[] pixels) {
        NativeImage image = texture.getPixels();
        for (int i = 0; i < pixels.length; i++) {
            image.setPixel(i % MapPainter.SIZE, i / MapPainter.SIZE, pixels[i]);
        }
        texture.upload();
    }

    void close() {
        Minecraft.getInstance().getTextureManager().release(id);
    }
}
