package com.fjordsandfathoms.client;

import com.fjordsandfathoms.platform.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.util.Mth;

/** A cloud of a fog bank. */
final class FogPuff extends TextureSheetParticle {
    private static final int SPRITES = 3;
    private static final int FADE_TICKS = 40;

    private final float thickest;

    FogPuff(ClientLevel level, double x, double y, double z, float light) {
        super(level, x, y, z);
        TextureAtlas atlas = (TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        setSprite(atlas.getSprite(Mc.id("fog_puff_" + random.nextInt(SPRITES))));
        hasPhysics = false;
        lifetime = 160 + random.nextInt(120);
        quadSize = 5 + random.nextFloat() * 6;
        float shade = (0.86F + random.nextFloat() * 0.1F) * light;
        setColor(shade * 0.96F, shade * 0.99F, shade);
        thickest = 0.35F + random.nextFloat() * 0.3F;
        alpha = 0;
        roll = oRoll = random.nextInt(4) * Mth.HALF_PI;
        xd = (random.nextDouble() - 0.5) * 0.03;
        yd = 0;
        zd = (random.nextDouble() - 0.5) * 0.03;
    }

    @Override
    public void tick() {
        xo = this.x;
        yo = this.y;
        zo = this.z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        alpha = thickest * FogView.puffShare(this.x, this.y, this.z) * Math.min(1, Math.min(age, lifetime - age) / (float) FADE_TICKS);
        move(xd, yd, zd);
    }

    /** As bright as the open sky, also in the shadow of the bank. */
    @Override
    protected int getLightColor(float partial) {
        return 0xF000F0;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
