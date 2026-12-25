package com.sporeadds.sporeaddsmod.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** A fragment broken off the Biomass Armor: it tumbles, falls, lies on the ground a moment and fades. */
public class ArmorShardParticle extends TextureSheetParticle {
    private float spin;

    protected ArmorShardParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.xd = dx + (this.random.nextDouble() - 0.5D) * 0.04D;
        this.yd = dy + 0.08D + this.random.nextDouble() * 0.12D;
        this.zd = dz + (this.random.nextDouble() - 0.5D) * 0.04D;
        this.gravity = 0.85F;
        this.friction = 0.97F;
        this.lifetime = 26 + this.random.nextInt(26);
        this.quadSize = 0.045F + this.random.nextFloat() * 0.04F;
        this.setSize(0.08F, 0.08F);
        this.roll = this.random.nextFloat() * 6.2832F;
        this.oRoll = this.roll;
        this.spin = (this.random.nextFloat() - 0.5F) * 0.9F;
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        this.oRoll = this.roll;
        super.tick();
        if (this.onGround) {
            this.spin = 0.0F;
        }
        this.roll += this.spin;
        int left = this.lifetime - this.age;
        this.alpha = left < 10 ? Math.max(0.0F, left / 10.0F) : 1.0F;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double dx, double dy, double dz) {
            return new ArmorShardParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
