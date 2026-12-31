package com.fjordsandfathoms.client;

import com.fjordsandfathoms.FjordsAndFathoms;
import com.fjordsandfathoms.atlas.FogBank;
import com.fjordsandfathoms.terrain.Skerries;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Shows the fog banks: as clouds on the water from afar, and as thick fog to whoever sails into them. */
public final class FogView {
    private static final float BRIGHTEST_WATER = 0.42F;
    /** What is left of the daylight on the sea floor, and what someone with night vision makes of it. */
    private static final double DEEPEST_LIGHT = 0.08;
    private static final double DIVER_LIGHT = 0.6;
    /** The bank can be seen from this far away. */
    private static final double VISIBLE = 230;
    /** Clouds reach this far from the middle. */
    private static final double SPREAD = 62;
    private static final int PUFFS_PER_TICK = 2;
    /** How far one can see in the middle of a bank. */
    private static final float NEAR = 9;
    private static final float[] COLOR = {0.84F, 0.88F, 0.90F};

    private static float thickness;
    private static float lastThickness;

    private FogView() {
    }

    /** Called at the end of every client tick. */
    public static void tick(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        lastThickness = thickness;
        if (level == null || minecraft.player == null) {
            if (KnownWorld.terrain() != null) {
                KnownWorld.forget();
            }
            thickness = lastThickness = 0;
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        FogBank bank = level.dimension() == FjordsAndFathoms.SKERRIES ? new FogBank(0, 0, 0)
                : level.dimension() == Level.OVERWORLD ? KnownWorld.bank() : null;
        float target = 0;
        if (bank != null) {
            Vec3 eye = minecraft.player.getEyePosition();
            double distance = Math.hypot(bank.x() + 0.5 - eye.x, bank.z() + 0.5 - eye.z);
            double above = Math.max(0, eye.y - Skerries.SEA_LEVEL - 14) / 20;
            target = (float) (share((FogBank.EDGE - distance) / (FogBank.EDGE - FogBank.EXIT * 0.75)) * share(1 - above));
            if (distance < VISIBLE) {
                addPuffs(level, bank);
            }
        }
        thickness += (target - thickness) * 0.15F;
        if (thickness < 0.002F) {
            thickness = 0;
        }
    }

    private static double share(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private static void addPuffs(ClientLevel level, FogBank bank) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < PUFFS_PER_TICK; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double share = Math.sqrt(random.nextDouble());
            double x = bank.x() + Math.cos(angle) * share * SPREAD;
            double z = bank.z() + Math.sin(angle) * share * SPREAD;
            if (level.hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4)) {
                // Low at the edge, piled up in the middle.
                double y = Skerries.SEA_LEVEL + 1 + random.nextDouble() * (3 + 15 * (1 - share));
                Minecraft.getInstance().particleEngine.add(new FogPuff(level, x, y, z, light(level)));
            }
        }
    }

    /** Clouds vanish around the player, where the fog itself takes over. */
    static float puffShare(double x, double y, double z) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? 0 : (float) share((Math.sqrt(player.distanceToSqr(x, y, z)) - 12) / 24);
    }

    /** From 0.25 at midnight to 1 at noon. */
    private static float light(ClientLevel level) {
        return 0.25F + 0.75F * LightMc.daylight(level);
    }

    public static boolean isClear() {
        return thickness == 0 && lastThickness == 0;
    }

    private static float thickness(float partial) {
        return Mth.lerp(partial, lastThickness, thickness);
    }

    /** @param normal how far one can see without the bank */
    public static float end(float normal, float partial) {
        float thick = thickness(partial);
        // Visibility drops off fast at first, as if walking into a wall of fog.
        float limit = NEAR / Math.max(0.0001F, 1 - (float) Math.pow(1 - thick, 0.6)) + (1 - thick) * 12;
        return Math.min(normal, limit);
    }

    /** How much daylight is left where the camera is, from 1 at the surface of the Skerries to very little on the sea floor. Always 1 elsewhere. */
    public static float depthLight(ClientLevel level, double y) {
        if (level.dimension() != FjordsAndFathoms.SKERRIES) {
            return 1;
        }
        double down = share((Skerries.SEA_LEVEL - y) / 190);
        LocalPlayer player = Minecraft.getInstance().player;
        double least = player != null && player.hasEffect(MobEffects.NIGHT_VISION) ? DIVER_LIGHT : DEEPEST_LIGHT;
        return (float) (least + (1 - least) * Math.pow(1 - down, 1.7));
    }

    /**
     * What to multiply the color of the water with. The game turns the color of the water up to its brightest once the eyes of
     * the player got used to it, which makes a sea of cold green look like a swimming pool.
     */
    public static float waterShade(float light, float red, float green, float blue) {
        float brightest = Math.max(red, Math.max(green, blue));
        return brightest <= BRIGHTEST_WATER ? light : light * BRIGHTEST_WATER / brightest;
    }

    /** How far one can see under water, compared to the same water near the surface. */
    public static float depthSight(float light) {
        return 0.45F + 0.55F * light;
    }

    public static float[] tint(float red, float green, float blue, float partial) {
        float share = Math.min(1, thickness(partial) * 1.6F);
        float light = Math.max(red, Math.max(green, blue));
        return new float[]{Mth.lerp(share, red, COLOR[0] * light), Mth.lerp(share, green, COLOR[1] * light), Mth.lerp(share, blue, COLOR[2] * light)};
    }
}
