package com.sporeadds.sporeaddsmod.client.renderer.tentacle;

import com.sporeadds.sporeaddsmod.client.renderer.PehkuiPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The coil a tentacle wraps around its prey, shaped on the prey's own size. It starts on the side facing the owner,
 * where the chain from the owner ends, so both read as one tentacle. Points are relative to {@link #origin}.
 */
public final class TentacleCoil {

    /** The prey's position at this partial tick. */
    public final Vec3 origin;
    private final float baseHalf;
    private final float radiusSide;
    private final float radiusFront;
    private final float bottom;
    private final float top;
    private final float height;
    private final float turns;
    private final float startAngle;
    private final float direction;
    private final float age;
    private final Vector3f right;
    private final Vector3f forward;

    private TentacleCoil(LivingEntity prey, Entity owner, int slot, float partialTick, float age) {
        this.origin = prey.getPosition(partialTick);
        this.age = age;

        float width = PehkuiPose.visibleWidth(prey, partialTick);
        float tall = PehkuiPose.visibleHeight(prey, partialTick);
        float ownerScale = owner != null ? PehkuiPose.width(owner, partialTick) : 1.0F;
        float preySize = Mth.clamp(width / 0.6F * 0.4F + tall / 1.8F * 0.6F, 0.35F, 8.0F);
        this.baseHalf = Math.min(0.085F * Mth.clamp(Mth.sqrt(ownerScale * preySize), 0.45F, 4.0F), width * 0.45F + 0.03F);
        this.height = tall;

        // Bipeds are slim front to back and the coil pins their arms; anything else gets a round coil on its hitbox.
        boolean biped = isBiped(prey);
        this.radiusSide = biped ? width * 0.9F : width * 0.5F + this.baseHalf * 0.55F;
        this.radiusFront = biped ? width * 0.27F + this.baseHalf : this.radiusSide;
        this.bottom = tall * (biped ? 0.34F : 0.28F);
        this.top = tall * 0.72F;
        // Low prey get fewer turns, or the coil would hide them.
        this.turns = Mth.clamp((this.top - this.bottom) / (3.0F * this.baseHalf), 1.3F, 2.4F);
        this.direction = slot % 2 == 0 ? -1.0F : 1.0F;

        float yaw = Mth.rotLerp(partialTick, prey.yBodyRotO, prey.yBodyRot) * Mth.DEG_TO_RAD;
        this.right = new Vector3f(-Mth.cos(yaw), 0.0F, -Mth.sin(yaw));
        this.forward = new Vector3f(-Mth.sin(yaw), 0.0F, Mth.cos(yaw));

        float angle = Mth.HALF_PI;
        if (owner != null) {
            Vec3 to = owner.getPosition(partialTick).subtract(this.origin);
            Vector3f flat = new Vector3f((float) to.x, 0.0F, (float) to.z);
            if (flat.lengthSquared() > 1.0E-4F) {
                angle = (float) Mth.atan2(flat.dot(this.forward) / this.radiusFront, flat.dot(this.right) / this.radiusSide);
            }
        }
        this.startAngle = angle;
    }

    public static TentacleCoil of(LivingEntity prey, Entity owner, int slot, float partialTick, float age) {
        return new TentacleCoil(prey, owner, slot, partialTick, age);
    }

    /** The point at {@code t}: 0 where it arrives from the owner, 1 at the tip. */
    public Vector3f point(float t) {
        float angle = this.startAngle + this.direction * Mth.TWO_PI * this.turns * t;
        // It squeezes its prey every so often.
        float wave = Math.max(0.0F, Mth.sin(this.age * 0.16F));
        float squeeze = 1.0F - 0.07F * wave * wave * wave * wave;
        float flare = 1.0F;
        if (t < 0.08F) {
            flare += (0.08F - t) / 0.08F * 0.35F;
        } else if (t > 0.86F) {
            flare += (t - 0.86F) / 0.14F * 0.5F;
        }
        float x = rounded(Mth.cos(angle)) * this.radiusSide * squeeze * flare;
        float z = rounded(Mth.sin(angle)) * this.radiusFront * squeeze * flare;
        float y = Mth.lerp(t, this.bottom, this.top)
                + 0.018F * this.height * Mth.sin(t * Mth.PI * 6.0F + this.age * 0.11F)
                + (t > 0.86F ? (t - 0.86F) / 0.14F * 0.09F * this.height : 0.0F);
        return new Vector3f(this.right).mul(x).fma(z, this.forward).add(0.0F, y, 0.0F);
    }

    /** Half the thickness at {@code t}: thick where it arrives, thin at the tip. */
    public float half(float t) {
        return this.baseHalf * (1.0F - 0.68F * (float) Math.pow(Mth.clamp(t, 0.0F, 1.0F), 1.6D));
    }

    /** A squarish circle, so the coil hugs Minecraft's boxy bodies. */
    private static float rounded(float c) {
        return Math.signum(c) * (float) Math.pow(Math.abs(c), 0.65D);
    }

    private static boolean isBiped(LivingEntity prey) {
        Object renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(prey);
        return renderer instanceof LivingEntityRenderer<?, ?> living && living.getModel() instanceof HumanoidModel<?>;
    }
}
