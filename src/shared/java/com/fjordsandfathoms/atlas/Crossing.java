package com.fjordsandfathoms.atlas;

import com.fjordsandfathoms.FjordsAndFathoms;
import com.fjordsandfathoms.platform.Mc;
import com.fjordsandfathoms.platform.Sounds;
import com.fjordsandfathoms.terrain.Island;
import com.fjordsandfathoms.terrain.Skerries;
import com.fjordsandfathoms.terrain.Terrain;
import com.fjordsandfathoms.world.SkerriesGenerator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Sailing through a fog bank, from the Overworld to the Skerries and back. */
public final class Crossing {
    /**
     * Passengers may only get back in once both they and the boat have arrived. A server that catches up after it was
     * slow can go through many ticks until then.
     */
    private static final int BOARDING_TIME = 1200;
    private static final int COOLDOWN = 60;

    /** Someone who still has to get back into a boat. */
    private static final class Boarding {
        private final ServerLevel level;
        private final UUID boat;
        private final UUID passenger;
        private final BlockPos place;
        private int ticksLeft = BOARDING_TIME;

        private Boarding(ServerLevel level, BlockPos place, UUID boat, UUID passenger) {
            this.level = level;
            this.place = place;
            this.boat = boat;
            this.passenger = passenger;
        }

        /** @return whether there is nothing left to do */
        private boolean tick() {
            Mc.keepLoaded(level, place);
            Entity vehicle = level.getEntity(boat);
            Entity rider = level.getEntity(passenger);
            if (rider != null && (rider.isPassenger() || Math.hypot(rider.getX() - place.getX(), rider.getZ() - place.getZ()) > 32)) {
                // They found another way to go on. Someone who only sinks still has to get back up into the boat.
                return true;
            }
            // A few ticks for the client to hear about the boat first.
            if (ticksLeft-- > BOARDING_TIME - 5 || vehicle == null || rider == null) {
                return ticksLeft <= 0;
            }
            Mc.board(rider, vehicle);
            return true;
        }
    }

    private static final List<Boarding> BOARDING = new ArrayList<>();
    private static final Map<UUID, Integer> CROSSED = new HashMap<>();
    /** Everyone who has reached the heart of a fog bank in a boat, and crosses over as soon as the other side is there. */
    private static final Set<UUID> IN_THE_HEART = new HashSet<>();
    /** Shown a little later, because the loading screen would hide them. */
    private static final Map<UUID, Component> GREETINGS = new HashMap<>();

    private Crossing() {
    }

    public static void tick() {
        // Once the boat has its first passenger the others follow in the same order.
        for (Iterator<Boarding> all = BOARDING.iterator(); all.hasNext(); ) {
            if (all.next().tick()) {
                all.remove();
            }
        }
    }

    public static void forget() {
        BOARDING.clear();
        GREETINGS.clear();
        CROSSED.clear();
        IN_THE_HEART.clear();
    }

    /** Takes a player's boat to the other side once it has reached the heart of a fog bank. */
    static void check(MinecraftServer server, ServerPlayer player, ServerLevel level, Voyage voyage) {
        UUID id = player.getUUID();
        if (server.getTickCount() < CROSSED.getOrDefault(id, 0)) {
            return;
        }
        Component greeting = GREETINGS.remove(id);
        if (greeting != null) {
            Mc.overlay(player, greeting);
        }
        Entity boat = player.getRootVehicle();
        boolean outwards = level.dimension() == Level.OVERWORLD;
        // The way home works without a map.
        boolean knowsTheWay = outwards ? voyage.bank != null && Navigator.carriesMap(player)
            : level.dimension() == FjordsAndFathoms.SKERRIES;
        double distance = !knowsTheWay ? Double.MAX_VALUE
            : outwards ? voyage.bank.distance(boat.getX(), boat.getZ()) : Math.hypot(boat.getX(), boat.getZ());
        if (distance > FogBank.EDGE || !Mc.isBoat(boat) || boat.level() != level || Math.abs(boat.getY() - level.getSeaLevel()) >= 10) {
            IN_THE_HEART.remove(id);
            return;
        }
        if (distance < FogBank.HEART && IN_THE_HEART.add(id)) {
            if (outwards) {
                voyage.bank = voyage.bank.enteredFrom(player.xo, player.zo);
            } else if (voyage.bank == null) {
                // Someone who never came through a fog bank.
                voyage.bank = OpenSea.find(server.overworld(), player.getX(), player.getZ());
            }
            Mc.logbookChanged(server);
            if (server.getLevel(FjordsAndFathoms.SKERRIES) == null) {
                FjordsAndFathoms.LOG.error("The dimension {} is missing from this world", FjordsAndFathoms.SKERRIES);
            }
        }
        // The other side loads while the boat is on its way through the fog, so that nobody has to wait for it.
        boolean inTheHeart = IN_THE_HEART.contains(id);
        if (voyage.bank != null || inTheHeart) {
            Arrival arrival = outwards ? there(server) : home(server, voyage.bank);
            if (arrival != null && arrival.isReady(inTheHeart)) {
                List<ServerPlayer> crew = sail(server, boat, arrival);
                welcome(server, crew, outwards ? voyage.bank : null);
            }
        }
    }

    /** @return null if the world doesn't have the dimension */
    private static Arrival there(MinecraftServer server) {
        ServerLevel skerries = server.getLevel(FjordsAndFathoms.SKERRIES);
        if (skerries == null) {
            return null;
        }
        // Out of the fog with the bow towards the first island.
        Island island = Terrain.of(SkerriesGenerator.terrainSeed(skerries.getSeed())).land().island(0, 0);
        return Arrival.at(skerries, 0, 0, Math.atan2(island.z(), island.x()));
    }

    private static Arrival home(MinecraftServer server, FogBank bank) {
        return bank == null ? Arrival.at(server.overworld(), 0, 0, 0)
            : Arrival.at(server.overworld(), bank.x(), bank.z(), bank.approach());
    }

    /** @param bank the one that they came through, or null if they are home again */
    private static void welcome(MinecraftServer server, List<ServerPlayer> crew, FogBank bank) {
        for (ServerPlayer sailor : crew) {
            if (bank != null) {
                // Everyone goes home the way they came, whoever had the map.
                Mc.logbook(server).of(sailor.getUUID()).bank = bank;
                Mc.award(sailor, "crossing");
            }
            GREETINGS.put(sailor.getUUID(), Component.translatable("message.fjords_and_fathoms." + (bank != null ? "arrived" : "home")));
        }
    }

    /** Moves a boat with everyone in it to another dimension. */
    private static List<ServerPlayer> sail(MinecraftServer server, Entity boat, Arrival to) {
        List<Entity> riders = List.copyOf(boat.getPassengers());
        List<ServerPlayer> crew = new ArrayList<>();
        riders.forEach(Entity::stopRiding);
        UUID id = boat.getUUID();
        Mc.moveTo(boat, to.level, to.x, to.y, to.z, to.yaw);
        for (Entity rider : riders) {
            UUID riderId = rider.getUUID();
            Mc.moveTo(rider, to.level, to.x, to.y + 0.5, to.z, to.yaw);
            BOARDING.add(new Boarding(to.level, to.place(), id, riderId));
            CROSSED.put(riderId, server.getTickCount() + COOLDOWN);
            IN_THE_HEART.remove(riderId);
            ServerPlayer sailor = server.getPlayerList().getPlayer(riderId);
            if (sailor != null) {
                crew.add(sailor);
                Sounds.crossing(sailor);
            }
        }
        return crew;
    }

    /** Where a boat comes out of a fog bank. */
    private record Arrival(ServerLevel level, double x, double y, double z, float yaw) {
        private static Arrival at(ServerLevel level, int bankX, int bankZ, double heading) {
            double x = middleOfChunk(bankX + Math.cos(heading) * FogBank.EXIT);
            double z = middleOfChunk(bankZ + Math.sin(heading) * FogBank.EXIT);
            return new Arrival(level, x, level.getSeaLevel() - 0.4, z, (float) Math.toDegrees(heading) - 90);
        }

        /** Water only carries a player once every chunk that they touch is loaded. In the middle that's just one. */
        private static double middleOfChunk(double coordinate) {
            return (Math.floor(coordinate / 16) + 0.5) * 16;
        }

        private BlockPos place() {
            return BlockPos.containing(x, y, z);
        }

        /**
         * Loads the place. The boat would be lost in a chunk that is not there yet.
         *
         * @param now whether to wait for it, or only to start
         * @return whether the boat can go there now
         */
        private boolean isReady(boolean now) {
            BlockPos place = place();
            Mc.keepLoaded(level, place);
            if (!now) {
                return false;
            }
            // Entities only move where the chunks around them are loaded too.
            for (int i = 0; i < 25; i++) {
                level.getChunk((place.getX() >> 4) + i % 5 - 2, (place.getZ() >> 4) + i / 5 - 2);
            }
            return level.isPositionEntityTicking(place);
        }
    }
}
