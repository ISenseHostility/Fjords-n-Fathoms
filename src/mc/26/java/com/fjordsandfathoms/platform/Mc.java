package com.fjordsandfathoms.platform;

import com.fjordsandfathoms.FjordsAndFathoms;
import com.fjordsandfathoms.atlas.Logbook;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Game calls that changed between Minecraft versions. This copy is for 26.1 and later. */
public final class Mc {
    /** The data fixer is never asked to change anything, but the game needs one to be named. */
    private static final SavedDataType<LogbookData> DATA = new SavedDataType<>(
            id("logbook"), () -> new LogbookData(new Logbook()), LogbookData.CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private Mc() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(FjordsAndFathoms.ID, path);
    }

    /** Whether something in a registry comes from this mod. */
    public static boolean isOwn(ResourceKey<?> key) {
        return key.identifier().getNamespace().equals(FjordsAndFathoms.ID);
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
        return server.overworld().getDataStorage().computeIfAbsent(DATA);
    }

    private static final class LogbookData extends SavedData {
        private static final Codec<LogbookData> CODEC = Codec.unboundedMap(Codec.STRING, Codec.STRING)
                .xmap(values -> new LogbookData(Logbook.load(values)), data -> data.logbook.save());

        private final Logbook logbook;

        private LogbookData(Logbook logbook) {
            this.logbook = logbook;
        }
    }

    /** Has a chest or barrel roll its contents when someone opens it. */
    public static void fillWithLoot(WorldGenLevel level, BlockPos pos, String table) {
        RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), pos, ResourceKey.create(Registries.LOOT_TABLE, id("chests/" + table)));
    }

    public static void spawnDrownedAt(WorldGenLevel level, BlockPos spawner) {
        if (level.getBlockEntity(spawner) instanceof SpawnerBlockEntity entity) {
            entity.setEntityId(BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("drowned")), level.getRandom());
        }
    }

    // --- content

    public static BlockBehaviour.Properties blockProperties(String name) {
        return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id(name)));
    }

    public static BlockBehaviour.Properties noCollision(BlockBehaviour.Properties properties) {
        return properties.noCollision();
    }

    public static Item.Properties itemProperties(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name)));
    }

    public static Item.Properties blockItemProperties(String name) {
        return itemProperties(name).useBlockDescriptionPrefix();
    }

    /** Adds two lines below the name of the item, which say what it is for. */
    public static Item.Properties explain(Item.Properties properties, String key) {
        List<Component> lines = new ArrayList<>();
        for (int line = 1; line <= 2; line++) {
            lines.add(Component.translatable("tooltip.fjords_and_fathoms." + key + "." + line).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)));
        }
        return properties.component(DataComponents.LORE, new ItemLore(lines));
    }

    /** Suspicious stew made with it lets you jump higher. */
    public static Block flower(BlockBehaviour.Properties properties) {
        return new FlowerBlock(MobEffects.JUMP_BOOST, 8, properties);
    }

    /** An ore that drops experience. */
    public static Block gemOre(BlockBehaviour.Properties properties) {
        return new DropExperienceBlock(UniformInt.of(3, 7), properties);
    }

    public static Block shortGrass() {
        return Blocks.SHORT_GRASS;
    }

    // --- players

    /** What a cooldown is counted for. */
    public static ItemStack cooldownKey(ItemStack stack) {
        return stack;
    }

    /** Shows a line above the hotbar. */
    public static void overlay(ServerPlayer player, Component text) {
        player.sendOverlayMessage(text);
    }

    /** Grants an advancement of this mod. */
    public static void award(ServerPlayer player, String name) {
        AdvancementHolder advancement = ((ServerLevel) player.level()).getServer().getAdvancements().get(id(name));
        if (advancement != null) {
            player.getAdvancements().award(advancement, "done");
        }
    }

    public static boolean isBoat(Entity entity) {
        return entity instanceof AbstractBoat;
    }

    /** Moves a player or any other entity to another dimension. Entities keep their UUID, but not their identity. */
    public static void moveTo(Entity entity, ServerLevel level, double x, double y, double z, float yaw) {
        entity.teleportTo(level, x, y, z, Set.of(), yaw, 0, true);
    }

    /** Keeps a place and what's around it loaded for the next 300 ticks, like the other side of a Nether portal. */
    public static void keepLoaded(ServerLevel level, BlockPos pos) {
        level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(pos), 3);
    }

    public static void board(Entity rider, Entity vehicle) {
        rider.startRiding(vehicle, true, true);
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
