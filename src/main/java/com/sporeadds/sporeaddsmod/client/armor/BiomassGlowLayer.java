package com.sporeadds.sporeaddsmod.client.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sporeadds.sporeaddsmod.armor.BiomassArmor;
import com.sporeadds.sporeaddsmod.armor.BiomassPiece;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** The glowing parts of the caustic and abyssal armor (acid glands, lures), drawn full bright over the armor. */
final class BiomassGlowLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    BiomassGlowLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        for (EquipmentSlot slot : BiomassArmor.SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!(stack.getItem() instanceof BiomassPiece piece)) {
                continue;
            }
            BiomassModelData data = BiomassArmorModels.data(piece.set());
            BiomassArmorModel model = data == null || !data.glow() ? null : BiomassArmorModels.get(piece.set(), slot);
            if (model == null) {
                continue;
            }
            getParentModel().copyPropertiesTo((HumanoidModel<T>) (HumanoidModel<?>) model);
            model.showOnly(slot);
            int stage = BiomassArmor.stageOf(stack);
            model.animate(entity, stage, limbSwing, limbSwingAmount, ageInTicks);
            float glow = 0.78F + 0.22F * Mth.sin(ageInTicks * 0.09F + entity.getId());
            // Armor's own render type, not the eyes one: vanilla draws armor nudged towards the camera, and a layer
            // without that nudge ends up behind it and is never seen.
            VertexConsumer consumer = buffers.getBuffer(RenderType.armorCutoutNoCull(BiomassArmor.glowTexture(piece.set(), stage)));
            model.renderToBuffer(poseStack, consumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    FastColor.ARGB32.colorFromFloat(1.0F, glow, glow, glow));
        }
    }
}
