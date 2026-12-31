package com.fjordsandfathoms.atlas;

import com.fjordsandfathoms.Content;
import com.fjordsandfathoms.FjordsAndFathoms;
import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.platform.Sounds;
import com.fjordsandfathoms.terrain.Island;
import com.fjordsandfathoms.terrain.Landmark;
import com.fjordsandfathoms.terrain.LandmarkKind;
import com.fjordsandfathoms.terrain.Skerries;
import com.fjordsandfathoms.terrain.Terrain;
import com.fjordsandfathoms.world.SkerriesGenerator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;

/** Keeps everyone's map up to date: where the fog bank is, what they have seen, and what they have found. */
public final class Navigator {
    private static final int INTERVAL = 10;
    /** Time between two new marks, so that each message can be read. */
    private static final int MARK_PAUSE = 50;
    /** Everyone sees this many chunks far, and further from high up. */
    private static final double SIGHT = 6;
    private static final double SIGHT_PER_BLOCK = 0.05;
    private static final double FURTHEST_SIGHT = 14;
    private static final String[] DIRECTIONS = {"ahead", "ahead_right", "right", "behind_right", "behind", "behind_left", "left", "ahead_left"};

    /** What a client was told last. Starts over when the player joins, respawns or changes dimension. */
    private static final class Session {
        private final ServerPlayer player;
        private final Level level;
        private FogBank bank;
        private int nextMark;

        private Session(ServerPlayer player) {
            this.player = player;
            this.level = player.level();
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private Navigator() {
    }

    public static void tick(MinecraftServer server) {
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            if ((server.getTickCount() + player.getId()) % INTERVAL == 0 && player.isAlive()) {
                update(server, player);
            }
        }
        if (server.getTickCount() % 1200 == 0) {
            SESSIONS.keySet().removeIf(player -> server.getPlayerList().getPlayer(player) == null);
        }
    }

    /** Called when a server stops, because a single player game can start another world later. */
    public static void forget() {
        SESSIONS.clear();
    }

    private static void update(MinecraftServer server, ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        Voyage voyage = Mc.logbook(server).of(player.getUUID());
        Session session = SESSIONS.get(player.getUUID());
        boolean fresh = session == null || session.player != player || session.level != level;
        if (fresh) {
            session = new Session(player);
            SESSIONS.put(player.getUUID(), session);
        }
        if (level.dimension() == FjordsAndFathoms.SKERRIES) {
            if (fresh) {
                send(player, true, level, null, voyage.chart.seen(), voyage.chart.marks());
            }
            if (carriesMap(player)) {
                explore(server, player, level, voyage, session);
            }
        } else if (level.dimension() == Level.OVERWORLD) {
            FogBank bank = carriesMap(player) ? voyage.bank : null;
            if (fresh || !Objects.equals(bank, session.bank)) {
                session.bank = bank;
                send(player, fresh, level, bank, Map.of(), Map.of());
            }
            if (bank != null && holdsMap(player)) {
                pointTo(player, bank);
            }
        }
        Crossing.check(server, player, level, voyage);
    }

    public static boolean carriesMap(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).getItem() == Content.antiqueMap) {
                return true;
            }
        }
        return false;
    }

    private static boolean holdsMap(ServerPlayer player) {
        return player.getMainHandItem().getItem() == Content.antiqueMap || player.getOffhandItem().getItem() == Content.antiqueMap;
    }

    private static Terrain terrain(ServerLevel level) {
        return Terrain.of(SkerriesGenerator.terrainSeed(level.getSeed()));
    }

    private static void send(ServerPlayer player, boolean reset, ServerLevel level, FogBank bank, Map<Long, long[]> seen, Map<Long, Integer> marks) {
        // Copies, because the packet is written on another thread.
        Map<Long, long[]> regions = new HashMap<>();
        seen.forEach((region, words) -> regions.put(region, words.clone()));
        FjordsAndFathoms.platform().sendChart(player,
                new ChartSync(reset, SkerriesGenerator.terrainSeed(level.getSeed()), bank, regions, Map.copyOf(marks)));
    }

    // --- the way there

    /** Someone used the map. */
    public static void useMap(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        if (level.dimension() == FjordsAndFathoms.SKERRIES) {
            return;
        }
        if (level.dimension() != Level.OVERWORLD) {
            Mc.overlay(player, Component.translatable("message.fjords_and_fathoms.map_blank"));
            return;
        }
        MinecraftServer server = level.getServer();
        Logbook logbook = Mc.logbook(server);
        Voyage voyage = logbook.of(player.getUUID());
        // A map that points somewhere far away looks for a nearer bank.
        if (voyage.bank == null || voyage.bank.distance(player.getX(), player.getZ()) > 3000) {
            FogBank bank = logbook.nearestBank(player.getX(), player.getZ(), 1500);
            if (bank == null) {
                bank = OpenSea.find(level, player.getX(), player.getZ());
            }
            if (bank == null) {
                Mc.overlay(player, Component.translatable("message.fjords_and_fathoms.no_sea"));
                return;
            }
            voyage.bank = bank;
            Mc.logbookChanged(server);
            Sounds.discovery(player);
        }
        Mc.award(player, "root");
        pointTo(player, voyage.bank);
    }

    private static void pointTo(ServerPlayer player, FogBank bank) {
        double distance = bank.distance(player.getX(), player.getZ());
        if (distance < FogBank.EDGE * 0.7) {
            Mc.overlay(player, Component.translatable("message.fjords_and_fathoms.in_fog"));
            return;
        }
        double heading = Math.toDegrees(Math.atan2(bank.z() + 0.5 - player.getZ(), bank.x() + 0.5 - player.getX())) - 90;
        int direction = Math.floorMod(Math.round((heading - player.getYRot()) / 45), 8);
        Mc.overlay(player, Component.translatable("message.fjords_and_fathoms.fog_bank", (int) distance,
                Component.translatable("direction.fjords_and_fathoms." + DIRECTIONS[direction])));
    }

    // --- drawing the map

    private static void explore(MinecraftServer server, ServerPlayer player, ServerLevel level, Voyage voyage, Session session) {
        Terrain terrain = terrain(level);
        Chart chart = voyage.chart;
        Map<Long, long[]> changed = new HashMap<>();
        Map<Long, Integer> marked = new HashMap<>();

        double height = Math.max(0, player.getY() - Skerries.SEA_LEVEL);
        double sight = player.isUnderWater() ? 2 : Math.min(FURTHEST_SIGHT, SIGHT + height * SIGHT_PER_BLOCK);
        int midX = player.getBlockX() >> 4;
        int midZ = player.getBlockZ() >> 4;
        int reach = (int) Math.ceil(sight);
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                if (x * x + z * z <= sight * sight && chart.see(midX + x, midZ + z)) {
                    long region = Chart.regionOf(midX + x, midZ + z);
                    changed.put(region, chart.seen().get(region));
                }
            }
        }

        if (server.getTickCount() >= session.nextMark) {
            Landmark found = look(server, player, terrain, chart);
            if (found != null) {
                boolean explored = isThere(player, found);
                chart.marks().put(found.id(), explored ? Chart.EXPLORED : Chart.SIGHTED);
                marked.put(found.id(), chart.mark(found.id()));
                session.nextMark = server.getTickCount() + MARK_PAUSE;
                announce(player, terrain, found, explored);
            }
        }
        if (!changed.isEmpty() || !marked.isEmpty()) {
            Mc.logbookChanged(server);
            send(player, false, level, null, changed, marked);
        }
    }

    /** The nearest landmark that the map does not show yet, or that has just been reached. */
    private static Landmark look(MinecraftServer server, ServerPlayer player, Terrain terrain, Chart chart) {
        double horizon = server.getPlayerList().getViewDistance() * 16 + 16;
        Landmark nearest = null;
        double best = Double.MAX_VALUE;
        for (Landmark landmark : terrain.landmarks().around(player.getX(), player.getZ(), Math.min(horizon, LandmarkKind.FURTHEST_SIGHT))) {
            int known = chart.mark(landmark.id());
            double distance = landmark.distance(player.getX(), player.getZ());
            if (known == Chart.EXPLORED || distance >= best) {
                continue;
            }
            if (isThere(player, landmark) || known == Chart.UNKNOWN && canSee(player, terrain, landmark, distance)) {
                nearest = landmark;
                best = distance;
            }
        }
        return nearest;
    }

    private static boolean isThere(ServerPlayer player, Landmark landmark) {
        double above = player.getY() - landmark.y();
        return landmark.distance(player.getX(), player.getZ()) <= landmark.kind().reach() && above > -8 && above < landmark.kind().rise() + 12;
    }

    private static boolean canSee(ServerPlayer player, Terrain terrain, Landmark landmark, double distance) {
        LandmarkKind kind = landmark.kind();
        if (distance > kind.sight()) {
            return false;
        }
        if (kind.deep() || player.isUnderWater()) {
            return kind.deep() && player.isUnderWater() && Math.abs(player.getY() - landmark.y()) < kind.sight();
        }
        double heading = Math.toDegrees(Math.atan2(landmark.z() + 0.5 - player.getZ(), landmark.x() + 0.5 - player.getX())) - 90;
        double off = Math.abs(Math.floorMod(Math.round(heading - player.getYRot() + 180), 360) - 180);
        return (off < 45 || distance < 24) && terrain.landmarks().inSight(landmark, player.getX(), player.getEyeY(), player.getZ());
    }

    private static void announce(ServerPlayer player, Terrain terrain, Landmark landmark, boolean explored) {
        Component label = Component.translatable("landmark.fjords_and_fathoms." + landmark.kind().key() + (explored ? "" : ".unexplored"));
        Island island = landmark.kind() == LandmarkKind.FOG_BANK ? null : terrain.landmarks().islandOf(landmark);
        Mc.overlay(player, island == null ? Component.translatable("message.fjords_and_fathoms.marked", label)
                : Component.translatable("message.fjords_and_fathoms.marked_near", label, island.name()));
        Sounds.discovery(player);
        if (explored) {
            Mc.award(player, landmark.kind().key());
        } else if (landmark.kind() == LandmarkKind.SMOKE_SIGNAL) {
            Mc.award(player, "sighting");
        }
    }

    /** Reading a runestone puts everything else on the island on the map, except for what lies under water. */
    public static void readRunes(ServerPlayer player, BlockPos pos) {
        ServerLevel level = (ServerLevel) player.level();
        if (level.dimension() != FjordsAndFathoms.SKERRIES || !carriesMap(player)) {
            Mc.overlay(player, Component.translatable("message.fjords_and_fathoms.runes_unreadable"));
            return;
        }
        Terrain terrain = terrain(level);
        Landmark stone = null;
        for (Landmark landmark : terrain.landmarks().around(pos.getX(), pos.getZ(), 4)) {
            if (landmark.kind() == LandmarkKind.RUNESTONE) {
                stone = landmark;
            }
        }
        Island island = stone == null ? null : terrain.landmarks().islandOf(stone);
        if (island == null) {
            Mc.overlay(player, Component.translatable("message.fjords_and_fathoms.runes_worn"));
            return;
        }
        Chart chart = Mc.logbook(level.getServer()).of(player.getUUID()).chart;
        Map<Long, Integer> marked = new HashMap<>();
        for (Landmark landmark : terrain.landmarks().inCell(island.cellX(), island.cellZ())) {
            if (chart.mark(landmark.id()) == Chart.UNKNOWN) {
                chart.marks().put(landmark.id(), Chart.SIGHTED);
                marked.put(landmark.id(), Chart.SIGHTED);
            }
        }
        Set<Long> regions = new HashSet<>();
        int midX = (int) Math.floor(island.x()) >> 4;
        int midZ = (int) Math.floor(island.z()) >> 4;
        int reach = (int) Math.ceil((island.length() + island.width() * 1.25) / 16);
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                if (x * x + z * z <= reach * reach && chart.see(midX + x, midZ + z)) {
                    regions.add(Chart.regionOf(midX + x, midZ + z));
                }
            }
        }
        if (marked.isEmpty() && regions.isEmpty()) {
            Mc.overlay(player, Component.translatable("message.fjords_and_fathoms.runes_known", island.name()));
            return;
        }
        Map<Long, long[]> changed = new HashMap<>();
        regions.forEach(region -> changed.put(region, chart.seen().get(region)));
        Mc.logbookChanged(level.getServer());
        send(player, false, level, null, changed, marked);
        Mc.overlay(player, Component.translatable("message.fjords_and_fathoms.runes_read", island.name(), marked.size()));
        Sounds.discovery(player);
        Mc.award(player, "runes");
    }
}
