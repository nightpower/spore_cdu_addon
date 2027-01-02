package com.Harbinger.sporeaddon.client.mutation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** A seed, a petal or a grain of pollen. It floats, turns and sinks slowly. */
final class MandaraParticle extends TextureSheetParticle {
    private final float turn, drift;

    private MandaraParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        super(level, x, y, z);
        xd = dx;
        yd = dy;
        zd = dz;
        friction = 0.93F;
        gravity = 0.012F;
        lifetime = 50 + random.nextInt(50);
        quadSize = 0.07F + random.nextFloat() * 0.05F;
        turn = (random.nextFloat() - 0.5F) * 0.09F;
        drift = random.nextFloat() * Mth.TWO_PI;
        roll = oRoll = (random.nextFloat() - 0.5F) * 1.2F;
    }

    @Override
    public void tick() {
        super.tick();
        oRoll = roll;
        if (onGround) return;
        roll += turn;
        xd += Mth.cos(drift + age * 0.06F) * 0.0012;
        zd += Mth.sin(drift + age * 0.06F) * 0.0012;
    }

    @Override
    public float getQuadSize(float partialTick) {
        float time = age + partialTick;
        // Right before the eyes they would hide the view
        double near = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(getPos());
        return quadSize * Mth.clamp(Math.min(time / 6, (lifetime - time) / 12), 0, 1) * (float) Mth.clamp((near - 0.5) / 2.5, 0, 1);
    }

    /** They can be seen in the dark without shining. */
    @Override
    protected int getLightColor(float partialTick) {
        int light = super.getLightColor(partialTick);
        return Math.max(light & 0xFFFF, 0xA0) | light & 0xFFFF0000;
    }

    @Override
    public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_OPAQUE; }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            MandaraParticle particle = new MandaraParticle(level, x, y, z, dx, dy, dz);
            particle.pickSprite(sprites);
            return particle;
        }
    }
}
