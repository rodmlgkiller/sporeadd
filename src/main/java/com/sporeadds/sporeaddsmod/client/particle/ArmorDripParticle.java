package com.sporeadds.sporeaddsmod.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** A drop off the Biomass Armor: it swells for a moment, falls, and splats where it lands. */
public class ArmorDripParticle extends TextureSheetParticle {
    private static final int SWELL_TICKS = 6;
    private final SpriteSet sprites;
    private int landed;

    protected ArmorDripParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.gravity = 0.55F;
        this.friction = 0.98F;
        this.lifetime = 30 + this.random.nextInt(20);
        this.quadSize = 0.045F + this.random.nextFloat() * 0.02F;
        this.setSize(0.02F, 0.02F);
        this.setSprite(sprites.get(0, 2));
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        if (this.age < SWELL_TICKS) {
            return;
        }
        this.yd -= 0.04D * this.gravity;
        this.move(this.xd, this.yd, this.zd);
        this.xd *= this.friction;
        this.yd *= this.friction;
        this.zd *= this.friction;
        if (this.onGround) {
            this.xd = 0.0D;
            this.zd = 0.0D;
            this.setSprite(sprites.get(1, 2));
            this.quadSize *= 0.9F;
            if (++this.landed > 8) {
                this.remove();
            }
        } else {
            this.setSprite(sprites.get(this.yd < -0.18D ? 2 : 1, 2));
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double dx, double dy, double dz) {
            return new ArmorDripParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
