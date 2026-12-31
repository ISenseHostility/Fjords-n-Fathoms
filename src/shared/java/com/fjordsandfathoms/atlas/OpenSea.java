package com.fjordsandfathoms.atlas;

import com.fjordsandfathoms.platform.BiomeMc;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.server.level.ServerLevel;

/** Finds a place for a fog bank. Only asks for biomes, which does not generate any chunks. */
final class OpenSea {
    private static final int NEAREST = 220;
    private static final int FURTHEST = 6400;
    private static final int DIRECTIONS = 14;
    /** The sea has to reach at least this far around the bank. */
    private static final int ROOM = 56;

    private OpenSea() {
    }

    /** @return null if there is no ocean anywhere near */
    static FogBank find(ServerLevel level, double fromX, double fromZ) {
        double turn = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        for (double distance = NEAREST; distance <= FURTHEST; distance += 60 + distance * 0.08) {
            for (int i = 0; i < DIRECTIONS; i++) {
                double angle = turn + Math.PI * 2 * i / DIRECTIONS;
                int x = (int) Math.round(fromX + Math.cos(angle) * distance);
                int z = (int) Math.round(fromZ + Math.sin(angle) * distance);
                if (level.getWorldBorder().isWithinBounds(x, z) && isOpen(level, x, z)) {
                    return new FogBank(x, z, angle + Math.PI);
                }
            }
            turn += 0.37;
        }
        return null;
    }

    private static boolean isOpen(ServerLevel level, int x, int z) {
        if (!BiomeMc.isOcean(level, x, z)) {
            return false;
        }
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * i / 4;
            if (!BiomeMc.isOcean(level, x + (int) (Math.cos(angle) * ROOM), z + (int) (Math.sin(angle) * ROOM))) {
                return false;
            }
        }
        return true;
    }
}
