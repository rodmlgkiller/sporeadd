package com.sporeadds.sporeaddsmod.client.gui;

import com.Harbinger.Spore.Sentities.Matriarch.IkMatriarchCoolingTendrils;
import com.Harbinger.Spore.Sentities.Matriarch.Matriarch;
import com.Harbinger.Spore.Sentities.Matriarch.MatriarchOffensiveTentacles;
import com.Harbinger.Spore.Sentities.Matriarch.TentacleVectorHelper;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.slf4j.Logger;

import java.lang.reflect.Field;

/**
 * The Matriarch on her research page. A preview entity never ticks, and the game only places her neck, cooling tendrils and
 * attack tentacles while it runs, so her segments would be missing or bunched up: this poses her like a grown, idle
 * Matriarch and draws ALL of her, shrunk until she fits the room the page has.
 */
final class MatriarchBookPreview {
    private static final Logger LOGGER = LogUtils.getLogger();
    // Three quarters towards the reader and seen a little from above, so neck, head and tentacles all show
    private static final float VIEW_YAW = 135.0F;
    private static final float VIEW_PITCH = -15.0F;
    private static final float TURN = 12.0F; // degrees she turns after the mouse
    private static final int SETTLE_STEPS = 200;

    private final Matriarch matriarch;
    private final Extent extent = new Extent();

    MatriarchBookPreview(Matriarch matriarch) {
        this.matriarch = matriarch;
        pose();
        measure();
    }

    /** All of her inside the box (GUI pixels). */
    void render(GuiGraphics graphics, int left, int top, int width, int height, float mouseX) {
        if (extent.maxX <= extent.minX) {
            return;
        }
        float scale = Math.min(width / (extent.maxX - extent.minX), height / (extent.maxY - extent.minY));
        float centerX = left + width / 2.0F;
        float turn = (float) (Math.atan((mouseX - centerX) / 40.0F) / (Math.PI / 2.0)) * TURN;

        PoseStack pose = graphics.pose();
        pose.pushPose();
        // far enough forward that nothing of her sinks behind the page
        pose.translate(centerX, top + height / 2.0F, 50.0F - extent.minZ * scale);
        pose.scale(scale, scale, scale);
        pose.translate(-(extent.minX + extent.maxX) / 2.0F, -(extent.minY + extent.maxY) / 2.0F, 0.0F);
        view(pose, turn);

        Lighting.setupForEntityInInventory();
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        RenderSystem.runAsFancy(() -> dispatcher.render(matriarch, 0.0, 0.0, 0.0, 0.0F, 1.0F, pose, graphics.bufferSource(),
                LightTexture.FULL_BRIGHT));
        graphics.flush();
        dispatcher.setRenderShadow(true);
        pose.popPose();
        Lighting.setupFor3DItems();
    }

    /** Runs her own segment solvers until they come to rest, as a while in the world would. */
    private void pose() {
        MatriarchOffensiveTentacles[] tentacles = offensiveTentacles();
        for (int step = 0; step < SETTLE_STEPS; step++) {
            matriarch.getMatriarchBody().applyIK();
            for (IkMatriarchCoolingTendrils tendril : matriarch.getCoolingTendril()) {
                tendril.applyIK();
            }
            for (MatriarchOffensiveTentacles tentacle : tentacles) {
                tentacle.applyIK();
            }
        }
        // A client only draws the attack tentacles that a server has sent it: hand her these
        for (MatriarchOffensiveTentacles tentacle : tentacles) {
            matriarch.setClientTentacleVectors(tentacle.getSlot(),
                    tentacle.getEntities().stream().map(point -> new TentacleVectorHelper(point, -1)).toList());
        }
    }

    private MatriarchOffensiveTentacles[] offensiveTentacles() {
        try {
            Field field = Matriarch.class.getDeclaredField("matriarchOffensiveTentacles");
            field.setAccessible(true);
            return (MatriarchOffensiveTentacles[]) field.get(matriarch);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.warn("Spore's Matriarch changed: her research page shows her without attack tentacles", e);
            return new MatriarchOffensiveTentacles[0];
        }
    }

    /** Draws her, for every angle the mouse can turn her to, into something that only notes where the vertices land. */
    private void measure() {
        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(matriarch);
        for (float turn : new float[]{-TURN, 0.0F, TURN}) {
            PoseStack pose = new PoseStack();
            view(pose, turn);
            renderer.render(matriarch, 0.0F, 1.0F, pose, extent, LightTexture.FULL_BRIGHT);
        }
    }

    private static void view(PoseStack pose, float turn) {
        pose.scale(1.0F, 1.0F, -1.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
        pose.mulPose(Axis.XP.rotationDegrees(VIEW_PITCH));
        pose.mulPose(Axis.YP.rotationDegrees(VIEW_YAW + turn));
    }

    /** The box round every vertex pushed into it, in blocks. */
    private static final class Extent implements MultiBufferSource, VertexConsumer {
        private float minX = Float.MAX_VALUE;
        private float minY = Float.MAX_VALUE;
        private float minZ = Float.MAX_VALUE;
        private float maxX = -Float.MAX_VALUE;
        private float maxY = -Float.MAX_VALUE;

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return this;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }
}
