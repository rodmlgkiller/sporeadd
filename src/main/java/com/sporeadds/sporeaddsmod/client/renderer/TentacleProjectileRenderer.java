package com.sporeadds.sporeaddsmod.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sporeadds.sporeaddsmod.client.renderer.tentacle.TentacleCoil;
import com.sporeadds.sporeaddsmod.client.renderer.tentacle.TentacleMesh;
import com.sporeadds.sporeaddsmod.entity.Tentacle;
import com.sporeadds.sporeaddsmod.entity.projectile.TentacleProjectile;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The tentacle from the owner's back to the projectile (or to the coil around the victim it caught), with a claw at its
 * head while it flies. It is built in world space, so Pehkui's pose scale is undone and the thickness follows the owner.
 * In the owner's first-person view it comes in from the bottom of the screen instead, thin next to the camera.
 */
public class TentacleProjectileRenderer extends EntityRenderer<TentacleProjectile> {

    public TentacleProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(TentacleProjectile entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(TentacleProjectile entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        Entity owner = entity.getOwnerById() != null ? entity.getOwnerById() : entity.getOwner();
        if (owner != null) {
            poseStack.pushPose();
            PehkuiPose.undo(poseStack, entity, partialTick);
            drawTentacle(entity, owner, partialTick, poseStack, buffer, packedLight);
            poseStack.popPose();
        }
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private void drawTentacle(TentacleProjectile entity, Entity owner, float partialTick,
                              PoseStack poseStack, MultiBufferSource buffer, int light) {
        Vec3 here = entity.getPosition(partialTick);
        Camera view = this.entityRenderDispatcher.camera;
        Vector3f camera = relative(view.getPosition(), here);
        Minecraft minecraft = Minecraft.getInstance();
        boolean firstPerson = owner == minecraft.player && minecraft.getCameraEntity() == owner
                && minecraft.options.getCameraType().isFirstPerson();
        float scale = PehkuiPose.width(owner, partialTick);
        float age = entity.tickCount + partialTick;
        int slot = entity.getTentacleSlot();
        float side = slot == 1 ? -1.0F : slot == 3 ? 1.0F : 0.0F;

        float width = PehkuiPose.visibleWidth(owner, partialTick);
        float tall = PehkuiPose.visibleHeight(owner, partialTick);
        float yaw = (owner instanceof LivingEntity living
                ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot)
                : Mth.lerp(partialTick, owner.yRotO, owner.getYRot())) * Mth.DEG_TO_RAD;
        Vector3f forward = new Vector3f(-Mth.sin(yaw), 0.0F, Mth.cos(yaw));
        Vector3f right = new Vector3f(-Mth.cos(yaw), 0.0F, -Mth.sin(yaw));

        // Grows out of the owner's back, the three side by side; in first person it enters from the bottom of the view.
        Vector3f root;
        if (firstPerson) {
            root = new Vector3f(camera).fma(0.6F * scale, view.getLookVector())
                    .fma(-0.6F * scale, view.getUpVector())
                    .fma(-side * 0.55F * scale, view.getLeftVector());
        } else {
            root = relative(owner.getPosition(partialTick), here)
                    .add(0.0F, tall * 0.68F, 0.0F)
                    .fma(-width * 0.3F, forward)
                    .fma(side * width * 0.28F, right);
        }

        // Ends at the coil around the victim, or at the projectile itself while there is none.
        Tentacle wrap = entity.getTrackedTentacle();
        Entity victim = entity.getVictimById();
        TentacleCoil coil = null;
        if (wrap != null && !wrap.shouldHideRender() && victim instanceof LivingEntity prey && prey.isAlive()) {
            coil = TentacleCoil.of(prey, owner, wrap.getTentacleSlot(), partialTick, wrap.tickCount + partialTick);
        }

        Vector3f end;
        Vector3f arrival;
        if (coil != null) {
            Vector3f at = relative(coil.origin, here);
            end = coil.point(0.0F).add(at);
            arrival = coil.point(0.015F).add(at).sub(end);
        } else {
            end = new Vector3f();
            Vec3 motion = entity.getDeltaMovement();
            arrival = !entity.hasBeenShot() && motion.lengthSqr() > 0.01D
                    ? new Vector3f((float) motion.x, (float) motion.y, (float) motion.z)
                    : new Vector3f(end).sub(root);
        }
        if (arrival.lengthSquared() < 1.0E-8F) {
            arrival.set(forward);
        }
        arrival.normalize();

        // It leaves the back and swings out to its side (the middle one over the head) before going for the target.
        float arm = Math.min(root.distance(end) * 0.35F, 1.8F * scale);
        Vector3f leave = firstPerson
                ? new Vector3f(view.getLookVector()).mul(arm * 0.6F).fma(arm * 0.1F, view.getUpVector())
                : new Vector3f(forward).mul(-arm * 0.3F)
                        .add(0.0F, arm * (side == 0.0F ? 0.75F : 0.3F), 0.0F)
                        .fma(side * arm * 0.65F, right);

        List<Vector3f> path = path(root, leave.add(root), end, right, arrival, arm, scale, age, slot);
        float step = Math.max(0.17F * scale, TentacleMesh.length(path) / 100.0F);
        List<TentacleMesh.Node> nodes = TentacleMesh.nodes(TentacleMesh.resample(path, step), new Vector3f(0.0F, -1.0F, 0.0F));
        float total = Math.max(0.001F, nodes.get(nodes.size() - 1).arc);

        float rootHalf = 0.13F * scale;
        float tipHalf = coil != null ? coil.half(0.0F) : 0.065F * scale;
        float pulseAt = victim != null ? total - ((age * 0.25F * scale) % (total + scale)) : Float.NaN;
        for (TentacleMesh.Node node : nodes) {
            float knuckle = Math.max(0.0F, Mth.cos(node.arc * Mth.TWO_PI / (0.5F * scale)));
            node.half = Mth.lerp(node.arc / total, rootHalf, tipHalf) * (1.0F + 0.2F * knuckle * knuckle * knuckle * knuckle);
            if (victim != null) { // swallowing: a bulge runs from the victim to the owner
                float off = (node.arc - pulseAt) / (0.22F * scale);
                node.half *= 1.0F + 0.45F * (float) Math.exp(-off * off);
            }
            if (firstPerson) { // thin and plain next to the camera, so it never fills the screen
                float distance = node.pos.distance(camera);
                node.half *= Mth.clamp((distance - 0.3F * scale) / (2.5F * scale), 0.2F, 1.0F);
                node.bare = distance < 2.2F * scale;
            }
        }

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TentacleMesh.TEXTURE));
        TentacleMesh mesh = new TentacleMesh(poseStack, consumer, light, OverlayTexture.NO_OVERLAY);
        float texels = 16.0F / scale;
        int seed = entity.getId();

        mesh.tube(nodes, TentacleMesh.SKIN, TentacleMesh.BELLY, texels, seed);
        mesh.growths(nodes, texels, seed);
        if (!firstPerson) {
            drawRoot(mesh, nodes.get(0), texels, seed);
        }
        if (coil == null) {
            // Small while it is still next to the camera, so a freshly shot head is not right in the eyes.
            float near = firstPerson ? Mth.clamp((camera.length() - 0.6F * scale) / (2.0F * scale), 0.0F, 1.0F) : 1.0F;
            drawClaw(mesh, nodes.get(nodes.size() - 1), entity.hasBeenShot(), 0.06F * scale * near, texels, age, seed);
        }
    }

    /** A curve from the root through {@code p1}, arriving along {@code arrival}, writhing in between. */
    private static List<Vector3f> path(Vector3f root, Vector3f p1, Vector3f end, Vector3f right, Vector3f arrival,
                                       float arm, float scale, float age, int slot) {
        float distance = root.distance(end);
        Vector3f p2 = new Vector3f(end).fma(-arm, arrival);

        Vector3f span = new Vector3f(end).sub(root);
        Vector3f across = new Vector3f(span).cross(0.0F, 1.0F, 0.0F);
        if (across.lengthSquared() < 1.0E-6F) {
            across.set(right);
        }
        across.normalize();
        Vector3f over = new Vector3f(span).cross(across);
        if (over.lengthSquared() < 1.0E-6F) {
            over.set(0.0F, 1.0F, 0.0F);
        }
        over.normalize();

        float amplitude = Math.min(0.16F * scale, distance * 0.035F);
        int samples = Mth.clamp((int) (distance * 8.0F), 32, 240);
        List<Vector3f> points = new ArrayList<>(samples + 1);
        for (int i = 0; i <= samples; i++) {
            float t = (float) i / samples;
            float s = 1.0F - t;
            Vector3f p = new Vector3f(root).mul(s * s * s)
                    .fma(3.0F * s * s * t, p1)
                    .fma(3.0F * s * t * t, p2)
                    .fma(t * t * t, end);
            float envelope = Mth.sin(Mth.PI * t);
            float phase = t * distance * Mth.TWO_PI / (2.4F * scale);
            p.fma(Mth.sin(phase - age * 0.32F + slot * 2.1F) * amplitude * envelope, across)
                    .fma(Mth.cos(phase * 0.73F - age * 0.23F + slot * 1.3F) * amplitude * 0.7F * envelope, over);
            points.add(p);
        }
        return points;
    }

    /** The knot of flesh it grows from. */
    private static void drawRoot(TentacleMesh mesh, TentacleMesh.Node root, float texels, int seed) {
        float h = root.half;
        for (int k = 0; k < 6; k++) {
            Vector3f out = TentacleMesh.turned(root.belly, root.tangent, k * Mth.TWO_PI / 6.0F + 0.3F);
            float size = h * (0.55F + 0.35F * TentacleMesh.random(seed, k, 20));
            Vector3f x = TentacleMesh.turned(root.tangent, out, (TentacleMesh.random(seed, k, 21) - 0.5F) * 1.4F);
            Vector3f y = TentacleMesh.turned(out, x, (TentacleMesh.random(seed, k, 22) - 0.5F) * 0.8F);
            Vector3f z = new Vector3f(x).cross(y).normalize();
            Vector3f centre = new Vector3f(root.pos).fma(h * 0.95F, out).fma((k % 2) * h * 0.7F, root.tangent);
            mesh.cube(centre, x, y, z, size, size, size, k % 3 == 0 ? TentacleMesh.SAC : TentacleMesh.SKIN,
                    texels, seed + k);
        }
    }

    /** The grabbing head: a bulb with four bone hooks, open while it flies out and closed on the way back. */
    private static void drawClaw(TentacleMesh mesh, TentacleMesh.Node end, boolean returning,
                                 float minHalf, float texels, float age, int seed) {
        float h = Math.max(end.half, minHalf);
        Vector3f d = end.tangent;
        Vector3f p = end.belly;
        Vector3f q = end.side;

        mesh.cube(new Vector3f(end.pos).fma(h * 0.8F, d), p, q, d, h * 1.5F, h * 1.5F, h * 1.6F,
                TentacleMesh.SKIN, texels, seed);
        mesh.cube(new Vector3f(end.pos).fma(h * 1.7F, d), TentacleMesh.turned(p, d, Mth.PI / 4.0F),
                TentacleMesh.turned(q, d, Mth.PI / 4.0F), d, h * 1.15F, h * 1.15F, h * 1.2F,
                TentacleMesh.SAC, texels, seed + 1);
        float[][] pores = {{0.5F, 0.5F, 1.55F}, {1.2F, -1.55F, -0.3F}, {0.2F, 0.7F, -1.55F}}; // along d, p, q
        for (float[] pore : pores) {
            Vector3f at = new Vector3f(end.pos).fma(h * pore[0], d).fma(h * pore[1], p).fma(h * pore[2], q);
            mesh.cube(at, p, q, d, h * 0.24F, h * 0.24F, h * 0.24F, TentacleMesh.GLOW, texels, 0, LightTexture.FULL_BRIGHT);
        }

        float open = returning ? 0.15F : 0.75F + 0.18F * Mth.sin(age * 0.55F);
        for (int k = 0; k < 4; k++) {
            Vector3f out = TentacleMesh.turned(p, d, Mth.PI / 4.0F + k * Mth.HALF_PI);
            Vector3f base = new Vector3f(end.pos).fma(h * 1.4F, d).fma(h * 1.4F, out);
            Vector3f mid = new Vector3f(base).fma(h * 2.7F, new Vector3f(d).fma(open, out).normalize());
            Vector3f tip = new Vector3f(mid).fma(h * 2.2F, new Vector3f(d).fma(-0.6F, out).normalize());
            List<TentacleMesh.Node> hook = TentacleMesh.nodes(List.of(base, mid, tip), p);
            hook.get(0).half = h * 0.52F;
            hook.get(1).half = h * 0.36F;
            hook.get(2).half = h * 0.06F;
            mesh.tube(hook, TentacleMesh.BONE, TentacleMesh.BONE, texels, seed + k);
        }
    }

    private static Vector3f relative(Vec3 world, Vec3 origin) {
        return new Vector3f((float) (world.x - origin.x), (float) (world.y - origin.y), (float) (world.z - origin.z));
    }

    @Override
    public ResourceLocation getTextureLocation(TentacleProjectile entity) {
        return TentacleMesh.TEXTURE;
    }
}
