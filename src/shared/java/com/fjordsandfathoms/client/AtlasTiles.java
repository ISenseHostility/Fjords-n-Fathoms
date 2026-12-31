package com.fjordsandfathoms.client;

import com.fjordsandfathoms.atlas.Chart;
import com.fjordsandfathoms.terrain.Terrain;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The drawn pieces of the atlas, one for each region. */
final class AtlasTiles {
    /** Drawings are kept after the atlas is closed, because each one takes some time to make. */
    private static final int KEPT = 512;
    private static final Map<Long, CompletableFuture<int[]>> DRAWINGS = new LinkedHashMap<>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, CompletableFuture<int[]>> eldest) {
            return size() > KEPT;
        }
    };
    private static Terrain drawn;
    private static final ExecutorService PAINTERS = Executors.newFixedThreadPool(2, task -> {
        Thread thread = new Thread(task, "Atlas painter");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    private static final class Tile {
        private TileTexture texture;
        private int edition = -1;
    }

    private final Map<Long, Tile> tiles = new HashMap<>();

    /** The picture of a region, or null if nobody has seen it or it is not drawn yet. */
    TileTexture get(int regionX, int regionZ) {
        Terrain terrain = KnownWorld.terrain();
        Chart chart = KnownWorld.chart();
        if (terrain == null || !touches(chart, regionX, regionZ)) {
            return null;
        }
        if (drawn != terrain) {
            drawn = terrain;
            DRAWINGS.clear();
        }
        long region = Chart.region(regionX, regionZ);
        CompletableFuture<int[]> drawing = DRAWINGS.computeIfAbsent(region,
                none -> CompletableFuture.supplyAsync(() -> MapPainter.paint(terrain, regionX, regionZ), PAINTERS));
        if (!drawing.isDone() || drawing.isCompletedExceptionally()) {
            return null;
        }
        Tile tile = tiles.computeIfAbsent(region, none -> new Tile());
        if (tile.edition != KnownWorld.edition()) {
            tile.edition = KnownWorld.edition();
            if (tile.texture == null) {
                tile.texture = new TileTexture(regionX, regionZ);
            }
            tile.texture.upload(MapPainter.reveal(drawing.join(), chart, regionX, regionZ));
        }
        return tile.texture;
    }

    /** The torn edge of what is known can reach into the next region. */
    private static boolean touches(Chart chart, int regionX, int regionZ) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (chart.seen().containsKey(Chart.region(regionX + x, regionZ + z))) {
                    return true;
                }
            }
        }
        return false;
    }

    void close() {
        tiles.values().forEach(tile -> {
            if (tile.texture != null) {
                tile.texture.close();
            }
        });
        tiles.clear();
    }
}
