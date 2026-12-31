package com.fjordsandfathoms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Opens screens. This copy is for 26.2 and later. */
final class ScreenMc {
    private ScreenMc() {
    }

    static void open(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }
}
