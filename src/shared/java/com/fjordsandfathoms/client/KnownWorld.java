package com.fjordsandfathoms.client;

import com.fjordsandfathoms.atlas.Chart;
import com.fjordsandfathoms.atlas.ChartSync;
import com.fjordsandfathoms.atlas.FogBank;
import com.fjordsandfathoms.terrain.Terrain;

/** What the server has told this client. */
final class KnownWorld {
    private static Chart chart = new Chart();
    private static Terrain terrain;
    private static FogBank bank;
    /** Goes up whenever the chart changes, so that the atlas knows when to draw it again. */
    private static int edition;

    private KnownWorld() {
    }

    static void accept(ChartSync sync) {
        if (sync.reset()) {
            forget();
        }
        terrain = Terrain.of(sync.seed());
        bank = sync.bank();
        sync.seen().forEach(chart::replaceRegion);
        chart.marks().putAll(sync.marks());
        edition++;
    }

    static void forget() {
        chart = new Chart();
        terrain = null;
        bank = null;
        edition++;
    }

    static boolean isCharted() {
        return terrain != null && !chart.seen().isEmpty();
    }

    static Chart chart() {
        return chart;
    }

    static Terrain terrain() {
        return terrain;
    }

    /** The fog bank in the Overworld that the player's map leads to, or null. */
    static FogBank bank() {
        return bank;
    }

    static int edition() {
        return edition;
    }
}
