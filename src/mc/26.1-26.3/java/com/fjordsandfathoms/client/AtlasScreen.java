package com.fjordsandfathoms.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Passes everything on to the {@link AtlasView}. This copy is for 26.1 to 26.3. */
final class AtlasScreen extends Screen {
    private final AtlasView view = new AtlasView();

    AtlasScreen() {
        super(Component.translatable("item.fjords_and_fathoms.antique_map"));
    }

    @Override
    protected void init() {
        view.resize(width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        view.draw(new Brush(graphics), mouseX, mouseY);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent mouse, double byX, double byY) {
        view.drag(byX, byY);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double by) {
        view.zoom(mouseX, mouseY, by);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent key) {
        return view.key(key.key()) || super.keyPressed(key);
    }

    @Override
    public void removed() {
        view.close();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
