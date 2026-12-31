package com.fjordsandfathoms.platform;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/** Sounds that everyone near a player hears. */
public final class Sounds {
    private Sounds() {
    }

    /** Something new on the map. */
    public static void discovery(ServerPlayer player) {
        play(player, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 0.8F, 0.9F);
    }

    /** A bell in the fog. */
    public static void crossing(ServerPlayer player) {
        play(player, SoundEvents.BELL_RESONATE, 1, 0.6F);
    }

    public static void breath(ServerPlayer player) {
        play(player, SoundEvents.PLAYER_BREATH, 0.9F, 0.8F);
    }

    private static void play(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound((Entity) null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch);
    }
}
