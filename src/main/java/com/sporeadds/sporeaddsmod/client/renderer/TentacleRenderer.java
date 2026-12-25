package com.sporeadds.sporeaddsmod.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sporeadds.sporeaddsmod.client.renderer.tentacle.TentacleCoil;
import com.sporeadds.sporeaddsmod.client.renderer.tentacle.TentacleMesh;
import com.sporeadds.sporeaddsmod.entity.Tentacle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** The tentacle coiled around a grabbed victim, sized on the victim itself. */
public class TentacleRenderer extends EntityRenderer<Tentacle> {

    private static final int SAMPLES = 160;

    public TentacleRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(Tentacle entity, Frustum frustum, double camX, double camY, double camZ) {
        return !entity.shouldHideRender();
    }

    @Override
    public void render(Tentacle entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {

        if (entity.shouldHideRender()) {
            return;
        }

        if (entity.getAttachedTarget() instanceof LivingEntity prey) {
            float age = entity.tickCount + partialTick;
            TentacleCoil coil = TentacleCoil.of(prey, entity.getTentacleOwner(), entity.getTentacleSlot(), partialTick, age);

            poseStack.pushPose();
            PehkuiPose.undo(poseStack, entity, partialTick);
            Vec3 toPrey = coil.origin.subtract(entity.getPosition(partialTick));
            poseStack.translate(toPrey.x, toPrey.y, toPrey.z);

            int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(entity.hurtTime > 0 || entity.deathTime > 0));
            VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TentacleMesh.TEXTURE));
            drawCoil(new TentacleMesh(poseStack, consumer, packedLight, overlay), coil, entity.getId());
            poseStack.popPose();
        }

        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private void drawCoil(TentacleMesh mesh, TentacleCoil coil, int seed) {
        List<Vector3f> dense = new ArrayList<>(SAMPLES + 1);
        for (int i = 0; i <= SAMPLES; i++) {
            dense.add(coil.point((float) i / SAMPLES));
        }
        float thickness = coil.half(0.0F);
        float step = Math.max(thickness * 1.9F, TentacleMesh.length(dense) / 110.0F);
        List<TentacleMesh.Node> nodes = TentacleMesh.nodes(TentacleMesh.resample(dense, step), new Vector3f(0.0F, -1.0F, 0.0F));
        float total = nodes.get(nodes.size() - 1).arc;

        for (TentacleMesh.Node node : nodes) {
            float knuckle = Math.max(0.0F, Mth.cos(node.arc * Mth.TWO_PI / (thickness * 6.0F)));
            node.half = coil.half(node.arc / total) * (1.0F + 0.22F * knuckle * knuckle * knuckle * knuckle);

            // Suckers look out and down, fins and lumps up and out: all of it away from the prey.
            Vector3f out = new Vector3f(node.pos.x, 0.0F, node.pos.z);
            if (out.lengthSquared() > 1.0E-6F) {
                out.normalize();
            }
            TentacleMesh.orient(node, new Vector3f(out).mul(0.75F).add(0.0F, -0.66F, 0.0F));
            Vector3f crest = new Vector3f(out).mul(0.6F).add(0.0F, 0.8F, 0.0F);
            crest.fma(-crest.dot(node.tangent), node.tangent);
            if (crest.lengthSquared() > 1.0E-6F) {
                node.crest.set(crest.normalize());
            }
        }

        // A thicker tentacle shows bigger pixels, like any scaled-up creature.
        float texels = 16.0F * 0.085F / thickness;
        mesh.tube(nodes, TentacleMesh.SKIN, TentacleMesh.BELLY, texels, seed);
        mesh.cap(nodes.get(0), false, TentacleMesh.SKIN, texels);
        mesh.growths(nodes, texels, seed);
        drawBarb(mesh, nodes.get(nodes.size() - 1), texels, seed);
    }

    /** The hooked bone barb at the tip. */
    private void drawBarb(TentacleMesh mesh, TentacleMesh.Node end, float texels, int seed) {
        float h = end.half;
        List<Vector3f> hook = new ArrayList<>(3);
        hook.add(new Vector3f(end.pos));
        hook.add(new Vector3f(end.pos).fma(h * 2.4F, end.tangent).fma(h * 0.8F, end.crest));
        hook.add(new Vector3f(end.pos).fma(h * 3.2F, end.tangent).fma(h * 2.6F, end.crest));
        List<TentacleMesh.Node> barb = TentacleMesh.nodes(hook, end.belly);
        barb.get(0).half = h * 1.05F;
        barb.get(1).half = h * 0.65F;
        barb.get(2).half = h * 0.08F;
        mesh.tube(barb, TentacleMesh.BONE, TentacleMesh.BONE, texels, seed);
    }

    @Override
    public ResourceLocation getTextureLocation(Tentacle entity) {
        return TentacleMesh.TEXTURE;
    }
}
