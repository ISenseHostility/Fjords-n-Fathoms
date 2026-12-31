package com.fjordsandfathoms.client;

import com.fjordsandfathoms.platform.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Everything the atlas needs to draw itself. This copy is for 26.1 to 26.3. */
final class Brush {
    static final Identifier FRAME = Mc.id("textures/gui/atlas/frame.png");
    static final Identifier PARCHMENT = Mc.id("textures/gui/atlas/parchment.png");
    static final Identifier ICONS = Mc.id("textures/gui/atlas/icons.png");

    private final GuiGraphicsExtractor graphics;
    private final Font font = Minecraft.getInstance().font;

    Brush(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
    }

    void fill(int x0, int y0, int x1, int y1, int color) {
        graphics.fill(x0, y0, x1, y1, color);
    }

    void image(Identifier texture, int x, int y, int width, int height, int u, int v, int uWidth, int vHeight, int textureWidth, int textureHeight) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, uWidth, vHeight, textureWidth, textureHeight);
    }

    void tile(TileTexture tile, int x, int y, int size) {
        image(tile.id(), x, y, size, size, 0, 0, MapPainter.SIZE, MapPainter.SIZE, MapPainter.SIZE, MapPainter.SIZE);
    }

    int width(Component text) {
        return font.width(text);
    }

    void text(Component text, int x, int y, int color) {
        graphics.text(font, text, x, y, color, false);
    }

    void clip(int x0, int y0, int x1, int y1) {
        graphics.enableScissor(x0, y0, x1, y1);
    }

    void endClip() {
        graphics.disableScissor();
    }
}
