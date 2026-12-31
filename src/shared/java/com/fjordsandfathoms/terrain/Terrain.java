package com.fjordsandfathoms.terrain;

import java.util.LinkedHashMap;
import java.util.Map;

/** Everything there is to know about one world's Skerries. The generator, the atlas and the client share one copy per seed. */
public record Terrain(Skerries land, Strata strata, Landmarks landmarks) {
    private static final int KEPT = 4;
    private static final Map<Long, Terrain> KNOWN = new LinkedHashMap<>(8, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Terrain> eldest) {
            return size() > KEPT;
        }
    };

    public static Terrain of(long seed) {
        synchronized (KNOWN) {
            return KNOWN.computeIfAbsent(seed, Terrain::create);
        }
    }

    private static Terrain create(long seed) {
        Skerries land = new Skerries(seed);
        return new Terrain(land, new Strata(land), new Landmarks(land));
    }

    public long seed() {
        return land.seed();
    }
}
