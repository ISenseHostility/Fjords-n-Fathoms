package com.fjordsandfathoms;

import com.fjordsandfathoms.atlas.Crossing;
import com.fjordsandfathoms.atlas.Navigator;
import com.fjordsandfathoms.item.GearPerks;
import net.minecraft.server.MinecraftServer;

/** What happens on the server, called by the mixins. */
public final class ServerHooks {
    private ServerHooks() {
    }

    public static void tick(MinecraftServer server) {
        Navigator.tick(server);
        Crossing.tick();
        GearPerks.tick(server);
    }

    /** A single player game can start another world later. */
    public static void stopped() {
        Navigator.forget();
        Crossing.forget();
    }
}
