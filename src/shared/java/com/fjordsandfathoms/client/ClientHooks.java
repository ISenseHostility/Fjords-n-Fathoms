package com.fjordsandfathoms.client;

import com.fjordsandfathoms.atlas.ChartSync;

/** The only client class that shared code may call. Nothing here is loaded on a dedicated server. */
public final class ClientHooks {
    private ClientHooks() {
    }

    public static void openAtlas() {
        if (KnownWorld.isCharted()) {
            ScreenMc.open(new AtlasScreen());
        }
    }

    public static void accept(ChartSync sync) {
        KnownWorld.accept(sync);
    }
}
