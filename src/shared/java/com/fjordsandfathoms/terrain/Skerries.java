package com.fjordsandfathoms.terrain;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The shape of the whole dimension, worked out from one seed. It knows nothing about Minecraft: the world generator, the atlas
 * and the landmarks all ask it the same questions and get the same answers, for places that were never loaded too.
 */
public final class Skerries {
    /** The first block of air above the water. */
    public static final int SEA_LEVEL = 63;
    public static final int MIN_Y = -192;
    public static final int MAX_Y = 320;
    /** Each square of this size holds at most one island. */
    public static final int CELL = 640;

    private static final int LOWEST_FLOOR = MIN_Y + 8;
    private static final int HIGHEST_PEAK = 296;
    /** Travellers arrive at 0, 0, so there is always open water there and an island within sight. */
    private static final double HARBOR_CLEAR = 95;
    private static final double HARBOR_EDGE = 170;
    /** Skerries and sea stacks are placed on a finer grid than islands. */
    private static final int ROCK_CELL = 72;

    private static final Island NOTHING = new Island(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, new Island.Horn[0], null);

    private final long seed;
    private final ConcurrentHashMap<Long, Island> islands = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Rock> rocks = new ConcurrentHashMap<>();
    private final ThreadLocal<ColumnCache> columns = ThreadLocal.withInitial(ColumnCache::new);

    public Skerries(long seed) {
        this.seed = seed;
    }

    public long seed() {
        return seed;
    }

    /**
     * One column of the world.
     *
     * @param height the first block of air (or water) above the ground
     * @param inland 0 at the coast, 1 on the spine of an island, below 0 at sea
     * @param bare   how rocky the place is, from 0 for soil to 1 for a cliff on a horn
     */
    public record Column(double height, double inland, double bare) {
        public boolean isLand() {
            return height > SEA_LEVEL;
        }

        public Ground ground() {
            if (height <= SEA_LEVEL) {
                return height > SEA_LEVEL - 30 ? Ground.SHALLOWS : height > -148 ? Ground.FATHOMS : Ground.ABYSS;
            }
            return bare > 0.5 ? Ground.HORNS : height < SEA_LEVEL + 27 ? Ground.MEADOW : Ground.HEATH;
        }
    }

    /** Remembers recent columns, because the generator asks for the same column once for every block of its height. */
    private static final class ColumnCache {
        private static final int SIZE = 64;
        private final long[] keys = new long[SIZE * SIZE];
        private final Column[] values = new Column[SIZE * SIZE];
    }

    public Column column(int x, int z) {
        ColumnCache cache = columns.get();
        int slot = (x & ColumnCache.SIZE - 1) * ColumnCache.SIZE + (z & ColumnCache.SIZE - 1);
        long key = key(x, z);
        Column known = cache.values[slot];
        if (known != null && cache.keys[slot] == key) {
            return known;
        }
        Column column = shape(x, z);
        cache.keys[slot] = key;
        cache.values[slot] = column;
        return column;
    }

    /** The first block above the ground, on land and under water. */
    public int height(int x, int z) {
        return (int) Math.ceil(column(x, z).height());
    }

    static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    /** The island in a cell, or null if there is only sea. */
    public Island island(int cellX, int cellZ) {
        Island known = islands.computeIfAbsent(key(cellX, cellZ), none -> {
            Island planned = plan(cellX, cellZ);
            return planned == null ? NOTHING : planned;
        });
        return known == NOTHING ? null : known;
    }

    public static int cell(double block) {
        return (int) Noise.floor(block / CELL + 0.5);
    }

    private Island plan(int cellX, int cellZ) {
        boolean first = cellX == 0 && cellZ == 0;
        long islandSeed = Noise.hash(seed ^ 0x49534C45L, cellX, cellZ);
        Dice dice = new Dice(islandSeed);
        if (!first && dice.chance(0.14)) {
            return null;
        }
        double turn = dice.between(0, Math.PI * 2);
        double spine = dice.between(0, Math.PI);
        double size = first ? 0.35 : StrictMath.pow(dice.unit(), 1.3);
        double length = 30 + 175 * size;
        double width = dice.between(66, 90) + 46 * size;
        double x;
        double z;
        if (first) {
            // Lies broadside to the arrival, close enough to see at a short render distance.
            double distance = HARBOR_EDGE + width * 0.75;
            x = StrictMath.cos(turn) * distance;
            z = StrictMath.sin(turn) * distance;
            spine = turn + Math.PI / 2 + dice.between(-0.35, 0.35);
        } else {
            double spread = CELL * 0.5 - width * 0.8;
            x = cellX * (double) CELL + dice.between(-spread, spread) * 0.75;
            z = cellZ * (double) CELL + dice.between(-spread, spread) * 0.75;
        }
        double cos = StrictMath.cos(spine);
        double sin = StrictMath.sin(spine);

        // Half the islands carry a wall of mountains, like Lofoten. The others are open terraces with a lonely horn or two.
        boolean wall = !first && dice.chance(0.5);
        double ridge = wall ? dice.between(75, 135) : 0;
        double rise = wall ? dice.between(20, 42) : dice.between(52, 88);
        double fjords = dice.between(0.55, 1);

        int count = wall ? dice.whole(2, 4) : dice.whole(1, 2) + (size > 0.7 ? 1 : 0);
        Island.Horn[] horns = new Island.Horn[count];
        double from = dice.chance(0.5) ? -1 : 1;
        for (int i = 0; i < count; i++) {
            double along = wall ? Noise.lerp((i + dice.between(0.2, 0.8)) / count, -1, 1) * length
                    : from * (1 - 0.55 * i) * (length + width * dice.between(0.1, 0.35));
            double across = dice.between(-0.3, 0.3) * width;
            double height = first && i == 0 ? 125 : wall ? ridge + dice.between(15, 75) : dice.between(95, 190) - 35 * i;
            double radius = dice.between(30, 44) + height * 0.15;
            horns[i] = new Island.Horn(x + along * cos - across * sin, z + along * sin + across * cos, radius, height);
        }

        Island.Tarn tarn = null;
        if (dice.chance(wall ? 0.75 : 0.3) && size > 0.15) {
            double side = dice.chance(0.5) ? 1 : -1;
            double along = dice.between(-0.6, 0.6) * length;
            double across = side * width * dice.between(0.3, 0.42);
            tarn = new Island.Tarn(x + along * cos - across * sin, z + along * sin + across * cos, dice.between(21, 34));
        }
        return new Island(cellX, cellZ, islandSeed, x, z, cos, sin, length, width, rise, ridge, fjords, horns, tarn);
    }

    /** Every island whose land or slopes can reach this point. */
    private List<Island> around(double x, double z) {
        List<Island> found = new ArrayList<>(4);
        int cellX = cell(x);
        int cellZ = cell(z);
        for (int i = cellX - 1; i <= cellX + 1; i++) {
            for (int j = cellZ - 1; j <= cellZ + 1; j++) {
                Island island = island(i, j);
                if (island != null && length(x - island.x(), z - island.z()) < island.reach()) {
                    found.add(island);
                }
            }
        }
        return found;
    }

    private static double length(double x, double z) {
        return Math.sqrt(x * x + z * z);
    }

    private Column shape(double blockX, double blockZ) {
        // Bending the coordinates turns straight coasts into ragged ones.
        double x = blockX + 24 * Noise.layered(seed + 11, blockX / 150, blockZ / 150, 2) + 3.5 * Noise.simplex(seed + 12, blockX / 27, blockZ / 27);
        double z = blockZ + 24 * Noise.layered(seed + 13, blockX / 150, blockZ / 150, 2) + 3.5 * Noise.simplex(seed + 14, blockX / 27, blockZ / 27);

        double inland = -4;
        double land = 0;
        double bare = 0;
        double scale = 90;
        double lake = 0;
        for (Island island : around(x, z)) {
            double along = island.alongSpine(x, z);
            double across = island.acrossSpine(x, z);
            double width = island.width() * (0.86 + 0.3 * Noise.simplex(island.seed(), along / 85, 3));
            double past = Math.max(0, Math.abs(along) - island.length());
            double here = 1 - length(past, across) / width;

            // Fjords run in from the sides, across the spine.
            double fjord = Math.abs(Noise.simplex(island.seed() + 5, along / 145, across / 460));
            double cut = 1 - Noise.smooth(0.06, 0.3, fjord);
            here -= cut * island.fjords() * Noise.lerp(Noise.clamp(here), 1.05, 0.42);

            double peak = 0;
            double rock = 0;
            for (Island.Horn horn : island.horns()) {
                double dx = x - horn.x();
                double dz = z - horn.z();
                double distance = length(dx, dz);
                if (distance > horn.radius() * 1.5) {
                    continue;
                }
                // Buttresses: the foot of the horn reaches further out in some directions than in others.
                double inverse = distance < 0.01 ? 0 : 1 / distance;
                double buttress = Noise.simplex(island.seed() + 21, dx * inverse * 1.7 + horn.x(), dz * inverse * 1.7);
                double close = 1 - distance / (horn.radius() * (1 + 0.26 * buttress));
                if (close > 0) {
                    here = Noise.smoothMax(here, close * 1.1 - 0.05, 0.12);
                    peak = Math.max(peak, horn.height() * (0.3 * close + 0.7 * close * close));
                    rock = Math.max(rock, Noise.smooth(0.06, 0.2, close));
                }
            }
            if (island.ridge() > 0) {
                double crest = across - 0.28 * width * Noise.simplex(island.seed() + 31, along / 120, 7);
                double close = 1 - Math.abs(crest) / (width * 0.52) - past / (width * 0.9);
                if (close > 0) {
                    double broken = 0.45 + 0.75 * Noise.ridged(island.seed() + 32, along / 60, across / 90, 2) - 0.35 * cut;
                    peak = Math.max(peak, island.ridge() * Math.max(0, broken) * (0.35 * close + 0.65 * close * close));
                    rock = Math.max(rock, Noise.smooth(0.1, 0.32, close * broken));
                }
            }
            if (here <= inland) {
                continue;
            }
            inland = here;
            scale = width;
            land = here > 0 ? terraces(island, x, z, here) + rugged(peak, blockX, blockZ) : 0;
            bare = rock;
            lake = 0;
            if (island.tarn() != null) {
                double away = length(x - island.tarn().x(), z - island.tarn().z()) / island.tarn().radius();
                lake = 1 - Noise.smooth(0.55, 1.15, away);
            }
        }

        double fromArrival = length(blockX, blockZ);
        if (fromArrival < HARBOR_EDGE) {
            double open = 1 - Noise.smooth(HARBOR_CLEAR, HARBOR_EDGE, fromArrival);
            inland = Math.min(inland, Noise.lerp(open, inland, -1.2));
        }
        // Flutes: the narrow grooves and pillars on the face of a sea cliff.
        inland += 0.022 * Noise.simplex(seed + 41, blockX / 8, blockZ / 8);

        double height;
        if (inland > 0) {
            height = SEA_LEVEL + 1 + land * Noise.smooth(0, 0.07, inland);
            if (lake > 0) {
                double bed = SEA_LEVEL - 19 + 4 * Noise.simplex(seed + 51, blockX / 19, blockZ / 19);
                height = Noise.lerp(lake * Noise.smooth(0.1, 0.28, inland), height, Math.min(height, bed));
            }
        } else {
            height = seaFloor(blockX, blockZ, -inland * scale);
        }
        Column rock = inland * scale > 4 ? null : rocks(blockX, blockZ, inland);
        if (rock != null && rock.height() > height) {
            return rock;
        }
        return new Column(Math.min(HIGHEST_PEAK, height), inland, bare);
    }

    /** Green steps with steep edges, that follow the outline of the island. */
    private double terraces(Island island, double x, double z, double inland) {
        double uneven = Noise.layered(seed + 61, x / 120, z / 120, 2);
        double climb = island.rise() * Math.pow(inland, 0.8) * (0.72 + 0.55 * uneven);
        // Some coasts are low shelves, others start with a cliff.
        double cliff = 17 * Noise.smooth(-0.25, 0.45, Noise.simplex(seed + 62, x / 130, z / 130));
        double shelf = Noise.smooth(0.05, 0.3, inland);
        climb = cliff + climb * Noise.lerp(cliff / 17, shelf, 1);

        double step = 14 + 3.5 * Noise.simplex(seed + 63, x / 210, z / 210);
        double level = climb / step + 0.22 * Noise.simplex(seed + 64, x / 52, z / 52);
        double whole = Math.floor(level);
        double part = level - whole;
        double edge = Noise.smooth(0.78, 0.93, part);
        // The flat of each step still leans a little, so that it reads as ground and not as a floor.
        return Math.max(0, (whole + edge) * step + Math.min(part, 0.78) * 2.4 * (1 - edge) + 0.8 * Noise.simplex(seed + 65, x / 17, z / 17));
    }

    /** Breaks the smooth cone of a horn into gullies and ribs, more so the higher it gets. */
    private double rugged(double peak, double x, double z) {
        if (peak <= 0) {
            return 0;
        }
        double ribs = Noise.ridged(seed + 71, x / 31, z / 31, 3) - 0.6;
        double teeth = Noise.simplex(seed + 72, x / 5.5, z / 5.5);
        return Math.max(0, peak * (1 + 0.38 * ribs) + 0.045 * peak * teeth);
    }

    private double seaFloor(double x, double z, double offshore) {
        double open = -122 + 34 * Noise.layered(seed + 81, x / 340, z / 340, 3) + 5 * Noise.simplex(seed + 82, x / 27, z / 27);
        double rift = Math.abs(Noise.simplex(seed + 83, x / 620, z / 620) + 0.12 * Noise.simplex(seed + 84, x / 90, z / 90));
        open -= 58 * (1 - Noise.smooth(0.015, 0.085, rift));

        // A narrow shelf along the coast, and then the wall of the fjord carries on under water.
        double shelf = 3 + 20 * Noise.smooth(-0.2, 0.7, Noise.simplex(seed + 85, x / 110, z / 110));
        double wall = offshore - shelf;
        double depth = 2.5 + Math.min(offshore, shelf) * 0.42;
        if (wall > 0) {
            double ledges = 5 * Noise.simplex(seed + 86, x / 21, z / 21);
            depth += wall * 2.6 + ledges * Noise.clamp(wall / 12);
        }
        return Math.max(LOWEST_FLOOR, Noise.smoothMax(open, SEA_LEVEL - depth, 14));
    }

    /** Low green skerries and tall sea stacks, scattered around the islands. */
    private Column rocks(double x, double z, double inland) {
        int cellX = (int) Noise.floor(x / ROCK_CELL);
        int cellZ = (int) Noise.floor(z / ROCK_CELL);
        Column best = null;
        for (int i = cellX - 1; i <= cellX + 1; i++) {
            for (int j = cellZ - 1; j <= cellZ + 1; j++) {
                Rock rock = rock(i, j);
                if (rock == null) {
                    continue;
                }
                double distance = length(x - rock.x(), z - rock.z());
                if (distance > rock.radius() * 1.5 + ROCK_CELL * 0.6) {
                    continue;
                }
                double ragged = rock.radius() * (1 + 0.3 * Noise.simplex(seed + 91, x / 9, z / 9) + 0.25 * Noise.simplex(seed + 92, x / 26, z / 26));
                double close = 1 - distance / ragged;
                double height;
                if (close <= 0) {
                    height = SEA_LEVEL - 1 - (distance - ragged) * (rock.stack() ? 6 : 4.2);
                } else if (rock.stack()) {
                    height = SEA_LEVEL + rock.top() * (0.55 + 0.45 * Noise.clamp(close * 1.6)) + 4 * Noise.simplex(seed + 93, x / 4, z / 4);
                } else {
                    height = SEA_LEVEL + 1 + rock.top() * Noise.smooth(0, 0.35, close);
                }
                if (best == null || height > best.height()) {
                    best = new Column(height, Math.max(inland, close * 0.3), rock.stack() ? 1 : 0);
                }
            }
        }
        return best;
    }

    /** A stack is a pillar of rock. The others are low and green. */
    private record Rock(double x, double z, double radius, double top, boolean stack) {
    }

    private static final Rock NO_ROCK = new Rock(0, 0, 0, 0, false);

    private Rock rock(int cellX, int cellZ) {
        Rock known = rocks.computeIfAbsent(key(cellX, cellZ), none -> {
            Rock planned = planRock(cellX, cellZ);
            return planned == null ? NO_ROCK : planned;
        });
        return known == NO_ROCK ? null : known;
    }

    private Rock planRock(int cellX, int cellZ) {
        Dice dice = new Dice(Noise.hash(seed ^ 0x524F434BL, cellX, cellZ));
        double x = (cellX + dice.unit()) * ROCK_CELL;
        double z = (cellZ + dice.unit()) * ROCK_CELL;
        // They come in groups, with open water between the groups.
        double crowd = Noise.smooth(-0.15, 0.55, Noise.simplex(seed + 94, x / 260, z / 260));
        if (!dice.chance(0.04 + 0.5 * crowd) || length(x, z) < HARBOR_CLEAR + 45 || shoreDistance(x, z) > 170) {
            return null;
        }
        boolean stack = dice.chance(0.45);
        return new Rock(x, z, stack ? dice.between(3.5, 8) : dice.between(9, 24), stack ? dice.between(12, 58) : dice.between(2, 9), stack);
    }

    /** Roughly how far out at sea a point is. */
    private double shoreDistance(double x, double z) {
        double nearest = Double.MAX_VALUE;
        for (Island island : around(x, z)) {
            double past = Math.max(0, Math.abs(island.alongSpine(x, z)) - island.length());
            nearest = Math.min(nearest, length(past, island.acrossSpine(x, z)) - island.width());
        }
        return nearest;
    }
}
