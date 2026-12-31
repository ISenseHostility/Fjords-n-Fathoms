package com.fjordsandfathoms.terrain;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/** Decides where every landmark goes. Like the terrain itself, this needs no loaded chunks. */
public final class Landmarks {
    /** Landmarks may build this far out from their middle, which always stays inside the chunks around it. */
    public static final int MAX_RADIUS = 15;
    private static final int TRIES = 60;
    /** Builders level the ground a little. Sites above 7 are only used when an island has nothing better. */
    private static final double STEEPEST_SITE = 15;

    private final Skerries land;
    private final ConcurrentHashMap<Long, List<Landmark>> cells = new ConcurrentHashMap<>();

    public Landmarks(Skerries land) {
        this.land = land;
    }

    /** Everything that belongs to the island in one cell. */
    public List<Landmark> inCell(int cellX, int cellZ) {
        // Not computeIfAbsent, because planning takes a while and other chunks should not have to wait for it.
        long key = Skerries.key(cellX, cellZ);
        List<Landmark> known = cells.get(key);
        if (known == null) {
            known = List.copyOf(plan(cellX, cellZ));
            cells.put(key, known);
        }
        return known;
    }

    /** Everything within {@code distance} blocks. */
    public List<Landmark> around(double x, double z, double distance) {
        List<Landmark> found = new ArrayList<>();
        // An island can reach out of its own cell by about half a cell.
        double margin = distance + Skerries.CELL * 0.5;
        for (int i = Skerries.cell(x - margin); i <= Skerries.cell(x + margin); i++) {
            for (int j = Skerries.cell(z - margin); j <= Skerries.cell(z + margin); j++) {
                for (Landmark landmark : inCell(i, j)) {
                    if (landmark.distance(x, z) <= distance) {
                        found.add(landmark);
                    }
                }
            }
        }
        return found;
    }

    /** The island that a landmark belongs to, or null. */
    public Island islandOf(Landmark landmark) {
        int cellX = Skerries.cell(landmark.x());
        int cellZ = Skerries.cell(landmark.z());
        for (int i = cellX - 1; i <= cellX + 1; i++) {
            for (int j = cellZ - 1; j <= cellZ + 1; j++) {
                if (inCell(i, j).contains(landmark)) {
                    return land.island(i, j);
                }
            }
        }
        return null;
    }

    /** The landmarks whose middle lies in a chunk. */
    public List<Landmark> inChunk(int chunkX, int chunkZ) {
        List<Landmark> found = around(chunkX * 16 + 8, chunkZ * 16 + 8, 16);
        found.removeIf(landmark -> landmark.x() >> 4 != chunkX || landmark.z() >> 4 != chunkZ);
        return found;
    }

    /**
     * Whether nothing but air is in between, as far as the shape of the land goes.
     *
     * @param eyeY height of the eyes of whoever is looking
     */
    public boolean inSight(Landmark landmark, double eyeX, double eyeY, double eyeZ) {
        double distance = landmark.distance(eyeX, eyeZ);
        double top = landmark.y() + landmark.kind().rise();
        int steps = (int) Math.max(4, distance / 5);
        for (int step = 1; step < steps; step++) {
            double t = (double) step / steps;
            // The last bit is the ground that the landmark itself stands on.
            if (distance * (1 - t) < 10) {
                break;
            }
            double height = land.column((int) Math.floor(Noise.lerp(t, eyeX, landmark.x())), (int) Math.floor(Noise.lerp(t, eyeZ, landmark.z()))).height();
            if (height > Noise.lerp(t, eyeY, top) + 1) {
                return false;
            }
        }
        return true;
    }

    private List<Landmark> plan(int cellX, int cellZ) {
        List<Landmark> found = new ArrayList<>();
        boolean first = cellX == 0 && cellZ == 0;
        if (first) {
            found.add(new Landmark(LandmarkKind.FOG_BANK, 0, Skerries.SEA_LEVEL, 0, land.seed()));
        }
        Island island = land.island(cellX, cellZ);
        if (island == null) {
            return found;
        }
        Dice dice = new Dice(island.seed() ^ 0x4C414E44L);
        // The first island has one of everything a new arrival needs.
        add(found, first || dice.chance(0.8), flatSpot(island, dice, found, LandmarkKind.SMOKE_SIGNAL, 5, 0.15, 1, true));
        add(found, first || dice.chance(0.55), flatSpot(island, dice, found, LandmarkKind.RUNESTONE, 6, 0.1, 1, false));
        add(found, dice.chance(0.5), flatSpot(island, dice, found, LandmarkKind.WATCHTOWER, 4, 0.08, 0.4, true));
        add(found, first || dice.chance(0.6), shoreSpot(island, dice, found));
        Landmark maelstrom = seaSpot(island, dice);
        if (maelstrom != null && (first || dice.chance(0.75))) {
            found.add(maelstrom);
            add(found, true, hallSpot(maelstrom, dice));
        }
        add(found, true, summit(island));
        return found;
    }

    private static void add(List<Landmark> found, boolean wanted, Landmark landmark) {
        if (wanted && landmark != null) {
            found.add(landmark);
        }
    }

    private static boolean crowded(List<Landmark> found, int x, int z) {
        for (Landmark other : found) {
            if (other.distance(x, z) < 40) {
                return true;
            }
        }
        return false;
    }

    private Landmark at(LandmarkKind kind, int x, int y, int z) {
        return new Landmark(kind, x, y, z, Noise.hash(land.seed() ^ kind.ordinal(), x, z));
    }

    /** Level ground, inland between {@code from} and {@code to}. With {@code high}, the highest that turns up. */
    private Landmark flatSpot(Island island, Dice dice, List<Landmark> found, LandmarkKind kind, int radius, double from, double to, boolean high) {
        Landmark best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < TRIES; i++) {
            double along = dice.between(-1.1, 1.1) * (island.length() + island.width() * 0.6);
            double across = dice.between(-0.9, 0.9) * island.width();
            int x = (int) Math.round(island.x() + along * island.cos() - across * island.sin());
            int z = (int) Math.round(island.z() + along * island.sin() + across * island.cos());
            Skerries.Column middle = land.column(x, z);
            if (middle.height() < Skerries.SEA_LEVEL + 2 || middle.inland() < from || middle.inland() > to || middle.bare() > 0.45 || crowded(found, x, z)) {
                continue;
            }
            double uneven = unevenness(x, z, radius);
            double score = (uneven < 7 ? 0 : -100) - uneven * 2 + (high ? Math.min(middle.height() - Skerries.SEA_LEVEL, 70) * 0.12 : 0);
            if (uneven < STEEPEST_SITE && score > bestScore) {
                bestScore = score;
                best = at(kind, x, land.height(x, z), z);
            }
        }
        return best;
    }

    /** Difference between the highest and the lowest ground on a ring. */
    private double unevenness(int x, int z, int radius) {
        double low = land.column(x, z).height();
        double high = low;
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            double height = land.column(x + (int) Math.round(radius * StrictMath.cos(angle)), z + (int) Math.round(radius * StrictMath.sin(angle))).height();
            low = Math.min(low, height);
            high = Math.max(high, height);
        }
        return high - low;
    }

    /** Shallow water right at the coast. */
    private Landmark shoreSpot(Island island, Dice dice, List<Landmark> found) {
        for (int i = 0; i < TRIES; i++) {
            double angle = dice.between(0, Math.PI * 2);
            double x = island.x();
            double z = island.z();
            // Walks outwards from the middle until the land ends.
            for (int step = 0; step < 90; step++) {
                x += StrictMath.cos(angle) * 5;
                z += StrictMath.sin(angle) * 5;
                Skerries.Column here = land.column((int) x, (int) z);
                if (here.height() < Skerries.SEA_LEVEL - 40) {
                    // Open sea. The next coast belongs to another island.
                    break;
                }
                if (here.height() < Skerries.SEA_LEVEL && here.height() > Skerries.SEA_LEVEL - 6 && here.inland() < 0 && here.inland() > -0.4
                        && unevenness((int) x, (int) z, 6) < 9 && !crowded(found, (int) x, (int) z)) {
                    // High enough for its sides to stick out of the water.
                    return at(LandmarkKind.WRECK, (int) x, Math.max(Skerries.SEA_LEVEL - 3, land.height((int) x, (int) z)), (int) z);
                }
            }
        }
        return null;
    }

    /** Deep water that is still close to the island. */
    private Landmark seaSpot(Island island, Dice dice) {
        for (int i = 0; i < TRIES; i++) {
            double angle = dice.between(0, Math.PI * 2);
            double distance = island.length() * Math.abs(StrictMath.cos(angle)) + island.width() + dice.between(35, 130);
            double along = StrictMath.cos(angle) * distance;
            double across = StrictMath.sin(angle) * distance;
            int x = (int) Math.round(island.x() + along * island.cos() - across * island.sin());
            int z = (int) Math.round(island.z() + along * island.sin() + across * island.cos());
            if (land.column(x, z).height() < -90 && unevenness(x, z, 9) < 14 && Math.sqrt((double) x * x + (double) z * z) > 70) {
                return at(LandmarkKind.MAELSTROM, x, Skerries.SEA_LEVEL, z);
            }
        }
        return null;
    }

    /** Within a breath's swim of the maelstrom. */
    private Landmark hallSpot(Landmark maelstrom, Dice dice) {
        Landmark best = null;
        double flattest = Double.MAX_VALUE;
        for (int i = 0; i < 24; i++) {
            double angle = dice.between(0, Math.PI * 2);
            double distance = dice.between(26, 40);
            int x = maelstrom.x() + (int) Math.round(StrictMath.cos(angle) * distance);
            int z = maelstrom.z() + (int) Math.round(StrictMath.sin(angle) * distance);
            double uneven = unevenness(x, z, 8);
            if (uneven < flattest && land.column(x, z).height() < -80) {
                flattest = uneven;
                best = at(LandmarkKind.SUNKEN_HALL, x, land.height(x, z), z);
            }
        }
        return best;
    }

    /** The highest point of the tallest horn. */
    private Landmark summit(Island island) {
        int topX = 0;
        int topZ = 0;
        double top = Skerries.SEA_LEVEL + 70;
        boolean any = false;
        for (Island.Horn horn : island.horns()) {
            for (int dx = -48; dx <= 48; dx += 4) {
                for (int dz = -48; dz <= 48; dz += 4) {
                    double height = land.column((int) horn.x() + dx, (int) horn.z() + dz).height();
                    if (height > top) {
                        top = height;
                        topX = (int) horn.x() + dx;
                        topZ = (int) horn.z() + dz;
                        any = true;
                    }
                }
            }
        }
        if (!any) {
            return null;
        }
        int middleX = topX;
        int middleZ = topZ;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double height = land.column(middleX + dx, middleZ + dz).height();
                if (height > top) {
                    top = height;
                    topX = middleX + dx;
                    topZ = middleZ + dz;
                }
            }
        }
        return at(LandmarkKind.HORN, topX, land.height(topX, topZ), topZ);
    }
}
