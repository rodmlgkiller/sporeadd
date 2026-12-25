package com.sporeadds.sporeaddsmod.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sporeadds.sporeaddsmod.entity.projectile.ChainProjectileEntity;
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

public class ChainProjectileRenderer extends EntityRenderer<ChainProjectileEntity> {

    private static final ResourceLocation VANILLA_CHAIN_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/chain.png");
    private static final ResourceLocation MOD_CHAIN_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sporeadd", "textures/entity/chain.png");
    private static final ResourceLocation HOOK_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sporeadd", "textures/entity/hook.png");

    public ChainProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(ChainProjectileEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        Entity owner = entity.getOwner();
        if (owner != null) {
            poseStack.pushPose();
            // Everything below is placed in world space: undo Pehkui's scale, and let only the thickness follow it.
            float scale = PehkuiPose.width(entity, partialTicks);
            PehkuiPose.undo(poseStack, entity, partialTicks);

            if (entity.shakeTimer > 0) {
                float shakeIntensity = 0.15F * scale;
                float shakeX = (entity.level().random.nextFloat() - 0.5F) * shakeIntensity;
                float shakeY = (entity.level().random.nextFloat() - 0.5F) * shakeIntensity;
                float shakeZ = (entity.level().random.nextFloat() - 0.5F) * shakeIntensity;
                poseStack.translate(shakeX, shakeY, shakeZ);
            }

            boolean attached = entity.isAttached();
            Entity target = attached ? entity.level().getEntity(entity.getTargetId()) : null;

            Vec3 projPos = entity.getPosition(partialTicks);
            Vec3 startPos = owner.getPosition(partialTicks).add(0.0D, owner.getBbHeight() * 0.5D, 0.0D);

            Vec3 endPos = projPos.add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
            if (attached && target != null) {
                endPos = target.getPosition(partialTicks).add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            }

            Vec3 startRel = startPos.subtract(projPos);
            Vec3 endRel = endPos.subtract(projPos);

            VertexConsumer mainChainConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(VANILLA_CHAIN_TEXTURE));
            drawMainChain(poseStack, mainChainConsumer, startRel, endRel, packedLight, scale);

            if (!attached) {
                VertexConsumer hookConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(HOOK_TEXTURE));
                drawHookAtTip(poseStack, hookConsumer, startRel, endRel, packedLight, scale);
            }

            if (attached && target != null) {
                VertexConsumer wrappedChainConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(MOD_CHAIN_TEXTURE));
                drawWrappedChains(poseStack, wrappedChainConsumer, owner, projPos, partialTicks, packedLight, scale);
                drawWrappedChains(poseStack, wrappedChainConsumer, target, projPos, partialTicks, packedLight, scale);
            }

            poseStack.popPose();
        }

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private void drawMainChain(PoseStack poseStack, VertexConsumer vertexConsumer, Vec3 start, Vec3 end, int packedLight, float scale) {
        poseStack.pushPose();
        poseStack.translate(start.x, start.y, start.z);

        float dx = (float) (end.x - start.x);
        float dy = (float) (end.y - start.y);
        float dz = (float) (end.z - start.z);

        float distance = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        float yaw = (float) (Mth.atan2(dx, dz) * (180.0D / Math.PI));
        float pitch = (float) (Mth.atan2(dy, Mth.sqrt(dx * dx + dz * dz)) * (180.0D / Math.PI));

        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));

        PoseStack.Pose matrix = poseStack.last();

        float w = 0.25F * scale;
        float offsetX = 0.15F * scale;
        float offsetY = 0.15F * scale;
        float uvOffsetZ = 0.5F;
        float tiles = distance / scale;

        vertex(vertexConsumer, matrix, 0.0F, -w + offsetY, 0.0F, 0.0F, 0.0F, packedLight, 1, 0, 0);
        vertex(vertexConsumer, matrix, 0.0F,  w + offsetY, 0.0F, 1.0F, 0.0F, packedLight, 1, 0, 0);
        vertex(vertexConsumer, matrix, 0.0F,  w + offsetY, distance, 1.0F, tiles, packedLight, 1, 0, 0);
        vertex(vertexConsumer, matrix, 0.0F, -w + offsetY, distance, 0.0F, tiles, packedLight, 1, 0, 0);

        vertex(vertexConsumer, matrix, -w + offsetX, 0.0F, 0.0F, 0.0F, 0.0F + uvOffsetZ, packedLight, 0, 1, 0);
        vertex(vertexConsumer, matrix,  w + offsetX, 0.0F, 0.0F, 1.0F, 0.0F + uvOffsetZ, packedLight, 0, 1, 0);
        vertex(vertexConsumer, matrix,  w + offsetX, 0.0F, distance, 1.0F, tiles + uvOffsetZ, packedLight, 0, 1, 0);
        vertex(vertexConsumer, matrix, -w + offsetX, 0.0F, distance, 0.0F, tiles + uvOffsetZ, packedLight, 0, 1, 0);

        poseStack.popPose();
    }

    private void drawHookAtTip(PoseStack poseStack, VertexConsumer vertexConsumer, Vec3 start, Vec3 end, int packedLight, float scale) {
        poseStack.pushPose();
        poseStack.translate(start.x, start.y, start.z);

        float dx = (float) (end.x - start.x);
        float dy = (float) (end.y - start.y);
        float dz = (float) (end.z - start.z);

        float distance = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        float yaw = (float) (Mth.atan2(dx, dz) * (180.0D / Math.PI));
        float pitch = (float) (Mth.atan2(dy, Mth.sqrt(dx * dx + dz * dz)) * (180.0D / Math.PI));

        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
        poseStack.translate(0.0F, 0.15F * scale, distance);
        poseStack.mulPose(Axis.YP.rotationDegrees(45.0F));

        PoseStack.Pose matrix = poseStack.last();
        float hookW = 0.22F * scale;
        float hookH = 0.22F * scale;

        vertex(vertexConsumer, matrix, -hookW, -hookH, 0.0F, 0.0F, 1.0F, packedLight, 0, 0, 1);
        vertex(vertexConsumer, matrix,  hookW, -hookH, 0.0F, 1.0F, 1.0F, packedLight, 0, 0, 1);
        vertex(vertexConsumer, matrix,  hookW,  hookH, 0.0F, 1.0F, 0.0F, packedLight, 0, 0, 1);
        vertex(vertexConsumer, matrix, -hookW,  hookH, 0.0F, 0.0F, 0.0F, packedLight, 0, 0, 1);

        poseStack.popPose();
    }

    private void drawWrappedChains(PoseStack poseStack, VertexConsumer vc, Entity entity, Vec3 projPos,
                                   float partialTicks, int packedLight, float scale) {
        poseStack.pushPose();

        Vec3 anchor = entity.getPosition(partialTicks).add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
        Vec3 pos = anchor.subtract(projPos);
        poseStack.translate(pos.x, pos.y, pos.z);

        if (entity instanceof LivingEntity living) {
            float yRot = Mth.rotLerp(partialTicks, living.yBodyRotO, living.yBodyRot);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yRot));
        }

        float w = entity.getBbWidth() / 2.0F + 0.1F * scale;
        float chainH = 0.15F * scale;
        float uTiles = w * 4.0F / scale;

        float[][] rings = new float[][]{
                {15.0F, 0.0F, 10.0F, 1.0F},
                {-20.0F, 25.0F, -15.0F, 1.05F},
                {10.0F, 45.0F, -25.0F, 1.02F},
                {-12.0F, -30.0F, 20.0F, 0.98F}
        };

        for (float[] ring : rings) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(ring[0]));
            poseStack.mulPose(Axis.YP.rotationDegrees(ring[1]));
            poseStack.mulPose(Axis.ZP.rotationDegrees(ring[2]));
            poseStack.scale(ring[3], ring[3], ring[3]);

            PoseStack.Pose matrix = poseStack.last();

            addQuad(matrix, vc, -w, chainH, -w,  w, chainH, -w,  w, -chainH, -w, -w, -chainH, -w, uTiles, packedLight,  0, 0, -1);
            addQuad(matrix, vc,  w, chainH,  w, -w, chainH,  w, -w, -chainH,  w,  w, -chainH,  w, uTiles, packedLight,  0, 0,  1);
            addQuad(matrix, vc, -w, chainH,  w, -w, chainH, -w, -w, -chainH, -w, -w, -chainH,  w, uTiles, packedLight, -1, 0,  0);
            addQuad(matrix, vc,  w, chainH, -w,  w, chainH,  w,  w, -chainH,  w,  w, -chainH, -w, uTiles, packedLight,  1, 0,  0);

            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private void addQuad(PoseStack.Pose matrix, VertexConsumer vc,
                         float x1, float y1, float z1,
                         float x2, float y2, float z2,
                         float x3, float y3, float z3,
                         float x4, float y4, float z4,
                         float uTiles, int light,
                         float nx, float ny, float nz) {
        vertex(vc, matrix, x1, y1, z1, 0.0F, 0.0F, light, nx, ny, nz);
        vertex(vc, matrix, x2, y2, z2, uTiles, 0.0F, light, nx, ny, nz);
        vertex(vc, matrix, x3, y3, z3, uTiles, 1.0F, light, nx, ny, nz);
        vertex(vc, matrix, x4, y4, z4, 0.0F, 1.0F, light, nx, ny, nz);
    }

    private void vertex(VertexConsumer vc, PoseStack.Pose matrix,
                        float x, float y, float z,
                        float u, float v, int light,
                        float nx, float ny, float nz) {
        vc.addVertex(matrix.pose(), x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(matrix, nx, ny, nz)
                ;
    }

    @Override
    public boolean shouldRender(ChainProjectileEntity entity, Frustum camera, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public ResourceLocation getTextureLocation(ChainProjectileEntity entity) {
        return VANILLA_CHAIN_TEXTURE;
    }
}