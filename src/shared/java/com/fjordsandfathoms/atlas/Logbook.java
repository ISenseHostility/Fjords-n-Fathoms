package com.fjordsandfathoms.atlas;

import com.fjordsandfathoms.FjordsAndFathoms;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Everyone's {@link Voyage}. Saved with the world as plain text, which works the same in every Minecraft version. */
public final class Logbook {
    private final Map<UUID, Voyage> voyages = new HashMap<>();

    Voyage of(UUID player) {
        return voyages.computeIfAbsent(player, none -> new Voyage());
    }

    /** The nearest fog bank that anyone's map points to, so that friends set sail for the same one. Null if there is none in range. */
    FogBank nearestBank(double x, double z, double range) {
        FogBank nearest = null;
        for (Voyage voyage : voyages.values()) {
            if (voyage.bank != null && voyage.bank.distance(x, z) < (nearest == null ? range : nearest.distance(x, z))) {
                nearest = voyage.bank;
            }
        }
        return nearest;
    }

    /** Adds everything from an older logbook of the same world. Where both know a fog bank, the one from here stays. */
    public void join(Logbook older) {
        older.voyages.forEach((player, voyage) -> {
            Voyage own = of(player);
            if (own.bank == null) {
                own.bank = voyage.bank;
            }
            own.chart.join(voyage.chart);
        });
    }

    public Map<String, String> save() {
        Map<String, String> values = new LinkedHashMap<>();
        voyages.forEach((player, voyage) -> {
            String prefix = player + "/";
            if (voyage.bank != null) {
                values.put(prefix + "bank", voyage.bank.save());
            }
            voyage.chart.save(prefix, values);
        });
        return values;
    }

    public static Logbook load(Map<String, String> values) {
        Logbook logbook = new Logbook();
        values.forEach((key, value) -> {
            try {
                int slash = key.indexOf('/');
                Voyage voyage = logbook.of(UUID.fromString(key.substring(0, slash)));
                String rest = key.substring(slash + 1);
                if (rest.equals("bank")) {
                    voyage.bank = FogBank.load(value);
                } else {
                    voyage.chart.load(rest, value);
                }
            } catch (RuntimeException broken) {
                FjordsAndFathoms.LOG.warn("Skipped a damaged atlas entry: {}", key);
            }
        });
        return logbook;
    }
}
