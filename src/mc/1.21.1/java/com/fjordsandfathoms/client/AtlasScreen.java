package com.fjordsandfathoms.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Passes everything on to the {@link AtlasView}. This copy is for 1.21.1. */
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
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics, mouseX, mouseY, partial);
        view.draw(new Brush(graphics), mouseX, mouseY);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double byX, double byY) {
        view.drag(byX, byY);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double by) {
        view.zoom(mouseX, mouseY, by);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        return view.key(key) || super.keyPressed(key, scancode, modifiers);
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
