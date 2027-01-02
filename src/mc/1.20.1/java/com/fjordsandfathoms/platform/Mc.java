package com.fjordsandfathoms.platform;

import com.fjordsandfathoms.FjordsAndFathoms;
import com.fjordsandfathoms.atlas.Logbook;
import com.fjordsandfathoms.item.GearKind;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.saveddata.SavedData;

/** Game calls that changed between Minecraft versions. This copy is for 1.20.1. */
public final class Mc {
    private static final String FILE = FjordsAndFathoms.ID + "_logbook";

    private Mc() {
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(FjordsAndFathoms.ID, path);
    }

    /** Whether something in a registry comes from this mod. */
    public static boolean isOwn(ResourceKey<?> key) {
        return key.location().getNamespace().equals(FjordsAndFathoms.ID);
    }

    // --- world

    /** Everyone's atlas. It belongs to the whole server, so it is kept with the Overworld. */
    public static Logbook logbook(MinecraftServer server) {
        return data(server).logbook;
    }

    public static void logbookChanged(MinecraftServer server) {
        data(server).setDirty();
    }

    private static LogbookData data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(LogbookData::load, () -> new LogbookData(new Logbook()), FILE);
    }

    private static final class LogbookData extends SavedData {
        private final Logbook logbook;

        private LogbookData(Logbook logbook) {
            this.logbook = logbook;
        }

        private static LogbookData load(CompoundTag tag) {
            Map<String, String> values = new HashMap<>();
            for (String key : tag.getAllKeys()) {
                values.put(key, tag.getString(key));
            }
            return new LogbookData(Logbook.load(values));
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            logbook.save().forEach(tag::putString);
            return tag;
        }
    }

    /** Has a chest or barrel roll its contents when someone opens it. */
    public static void fillWithLoot(WorldGenLevel level, BlockPos pos, String table) {
        RandomizableContainerBlockEntity.setLootTable(level, level.getRandom(), pos, id("chests/" + table));
    }

    public static void spawnDrownedAt(WorldGenLevel level, BlockPos spawner) {
        if (level.getBlockEntity(spawner) instanceof SpawnerBlockEntity entity) {
            entity.setEntityId(EntityType.DROWNED, level.getRandom());
        }
    }

    // --- content

    public static BlockBehaviour.Properties blockProperties(String name) {
        return BlockBehaviour.Properties.of();
    }

    public static BlockBehaviour.Properties noCollision(BlockBehaviour.Properties properties) {
        return properties.noCollission();
    }

    public static Item.Properties itemProperties(String name) {
        return new Item.Properties();
    }

    public static Item.Properties blockItemProperties(String name) {
        return new Item.Properties();
    }

    /** Only newer versions can do this here. In 1.20.1 the items add {@link #explanation} themselves. */
    public static Item.Properties explain(Item.Properties properties, String key) {
        return properties;
    }

    /** Two lines below the name of an item, which say what it is for. */
    public static List<Component> explanation(String key) {
        return List.of(Component.translatable("tooltip.fjords_and_fathoms." + key + ".1").withStyle(ChatFormatting.GRAY),
                Component.translatable("tooltip.fjords_and_fathoms." + key + ".2").withStyle(ChatFormatting.GRAY));
    }

    /** Whether this version has a piece of gear. Spears came with 26.1. */
    public static boolean has(GearKind kind) {
        return kind != GearKind.SPEAR;
    }

    /** Suspicious stew made with it lets you jump higher. */
    public static Block flower(BlockBehaviour.Properties properties) {
        return new FlowerBlock(MobEffects.JUMP, 8, properties);
    }

    /** An ore that drops experience. */
    public static Block gemOre(BlockBehaviour.Properties properties) {
        return new DropExperienceBlock(properties, UniformInt.of(3, 7));
    }

    public static Block shortGrass() {
        return Blocks.GRASS;
    }

    // --- players

    /** What a cooldown is counted for. */
    public static Item cooldownKey(ItemStack stack) {
        return stack.getItem();
    }

    /** Shows a line above the hotbar. */
    public static void overlay(ServerPlayer player, Component text) {
        player.displayClientMessage(text, true);
    }

    /** Grants an advancement of this mod. */
    public static void award(ServerPlayer player, String name) {
        Advancement advancement = ((ServerLevel) player.level()).getServer().getAdvancements().getAdvancement(id(name));
        if (advancement != null) {
            player.getAdvancements().award(advancement, "done");
        }
    }

    public static boolean isBoat(Entity entity) {
        return entity instanceof Boat;
    }

    /** Moves a player or any other entity to another dimension. Entities keep their UUID, but not their identity. */
    public static void moveTo(Entity entity, ServerLevel level, double x, double y, double z, float yaw) {
        entity.teleportTo(level, x, y, z, Set.of(), yaw, 0);
    }

    /** Keeps a place and what's around it loaded for the next 300 ticks, like the other side of a Nether portal. */
    public static void keepLoaded(ServerLevel level, BlockPos pos) {
        level.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(pos), 3, pos);
    }

    public static void board(Entity rider, Entity vehicle) {
        rider.startRiding(vehicle, true);
    }

    /** Lets a diver swim fast and see in the dark, for as long as this is called at least once a second. */
    public static void helpDiver(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, false));
        // The view flickers when night vision has less than ten seconds left.
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
    }

    /** Ends what {@link #helpDiver} started, but not the effect of a potion or a beacon. */
    public static void leaveDiver(ServerPlayer player) {
        MobEffectInstance sight = player.getEffect(MobEffects.NIGHT_VISION);
        if (sight != null && sight.isAmbient() && !sight.isVisible() && !sight.showIcon()) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }
}
