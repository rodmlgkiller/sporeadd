package com.sporeadds.sporeaddsmod.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import virtuoel.pehkui.api.ScaleTypes;

/**
 * Pehkui scales the pose stack around an entity before its renderer runs (model width / height scale). A renderer that
 * places things in world space (chains, tentacles) has to undo that scale, or everything drifts away from the bodies it
 * should touch; thickness can then follow the scale on purpose.
 */
public final class PehkuiPose {

    private PehkuiPose() {
    }

    public static float width(Entity entity, float partialTick) {
        return safe(ScaleTypes.MODEL_WIDTH.getScaleData(entity).getScale(partialTick));
    }

    public static float height(Entity entity, float partialTick) {
        return safe(ScaleTypes.MODEL_HEIGHT.getScaleData(entity).getScale(partialTick));
    }

    /** Cancels the dispatcher's Pehkui scale. Call it first in render(), before any translate or rotation. */
    public static void undo(PoseStack poseStack, Entity entity, float partialTick) {
        float w = width(entity, partialTick);
        float h = height(entity, partialTick);
        poseStack.scale(1.0F / w, 1.0F / h, 1.0F / w);
    }

    /** How wide the entity looks: its hitbox without the hitbox scale, times the model scale. */
    public static float visibleWidth(Entity entity, float partialTick) {
        return entity.getBbWidth() / safe(ScaleTypes.HITBOX_WIDTH.getScaleData(entity).getScale()) * width(entity, partialTick);
    }

    public static float visibleHeight(Entity entity, float partialTick) {
        return entity.getBbHeight() / safe(ScaleTypes.HITBOX_HEIGHT.getScaleData(entity).getScale()) * height(entity, partialTick);
    }

    private static float safe(float scale) {
        return scale > 0.01F ? scale : 0.01F;
    }
}
