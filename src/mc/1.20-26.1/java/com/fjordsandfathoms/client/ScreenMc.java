package com.fjordsandfathoms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Opens screens. This copy is for 1.20.1 to 26.1. */
final class ScreenMc {
    private ScreenMc() {
    }

    static void open(Screen screen) {
        Minecraft.getInstance().setScreen(screen);
    }
}
