package com.fjordsandfathoms.client;

import com.fjordsandfathoms.platform.Mc;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Everything the atlas needs to draw itself. This copy is for 1.20.1 and 1.21.1. */
final class Brush {
    static final ResourceLocation FRAME = Mc.id("textures/gui/atlas/frame.png");
    static final ResourceLocation PARCHMENT = Mc.id("textures/gui/atlas/parchment.png");
    static final ResourceLocation ICONS = Mc.id("textures/gui/atlas/icons.png");

    private final GuiGraphics graphics;
    private final Font font = Minecraft.getInstance().font;

    Brush(GuiGraphics graphics) {
        this.graphics = graphics;
    }

    void fill(int x0, int y0, int x1, int y1, int color) {
        graphics.fill(x0, y0, x1, y1, color);
    }

    void image(ResourceLocation texture, int x, int y, int width, int height, int u, int v, int uWidth, int vHeight, int textureWidth, int textureHeight) {
        RenderSystem.enableBlend();
        graphics.blit(texture, x, y, width, height, u, v, uWidth, vHeight, textureWidth, textureHeight);
        RenderSystem.disableBlend();
    }

    void tile(TileTexture tile, int x, int y, int size) {
        image(tile.id(), x, y, size, size, 0, 0, MapPainter.SIZE, MapPainter.SIZE, MapPainter.SIZE, MapPainter.SIZE);
    }

    int width(Component text) {
        return font.width(text);
    }

    void text(Component text, int x, int y, int color) {
        graphics.drawString(font, text, x, y, color, false);
    }

    void clip(int x0, int y0, int x1, int y1) {
        graphics.enableScissor(x0, y0, x1, y1);
    }

    void endClip() {
        graphics.disableScissor();
    }
}
