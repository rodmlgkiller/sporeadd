package com.sporeadds.sporeaddsmod.client.armor;

import com.sporeadds.sporeaddsmod.armor.BiomassArmor;
import com.sporeadds.sporeaddsmod.armor.BiomassPiece;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** Draws the Biomass Armor with its own model, animated, in the place of the vanilla armor model. */
final class BiomassClientExtensions implements IClientItemExtensions {
    @Override
    public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
        if (stack.getItem() instanceof BiomassPiece piece) {
            BiomassArmorModel model = BiomassArmorModels.get(piece.set(), slot);
            if (model != null) {
                return model;
            }
        }
        return original;
    }

    @Override
    public void setupModelAnimations(LivingEntity entity, ItemStack stack, EquipmentSlot slot, Model model, float limbSwing,
                                     float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (model instanceof BiomassArmorModel armor) {
            armor.animate(entity, BiomassArmor.stageOf(stack), limbSwing, limbSwingAmount, ageInTicks);
        }
    }

    /** The material is leather: one white pass with our texture, no second (overlay) pass. */
    @Override
    public int getArmorLayerTintColor(ItemStack stack, LivingEntity entity, ArmorMaterial.Layer layer, int layerIdx, int fallbackColor) {
        return layerIdx == 0 ? -1 : 0;
    }
}
