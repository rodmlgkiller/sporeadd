package com.sporeadds.sporeaddsmod.client.armor;

import com.sporeadds.sporeaddsmod.armor.BiomassArmor;
import com.sporeadds.sporeaddsmod.armor.BiomassPiece;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Draws the Biomass Armor with its own model, animated, in the place of the vanilla armor model. */
public final class BiomassClientExtensions implements IClientItemExtensions {
    public static final IClientItemExtensions INSTANCE = new BiomassClientExtensions();

    private BiomassClientExtensions() {
    }

    /** Forge 1.20.1 has no separate animation hook, so the model is posed here, with the values the renderer uses. */
    @Override
    public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
        if (stack.getItem() instanceof BiomassPiece piece) {
            BiomassArmorModel model = BiomassArmorModels.get(piece.set(), slot);
            if (model != null) {
                float partial = Minecraft.getInstance().getFrameTime();
                boolean walking = !entity.isPassenger() && entity.isAlive();
                float limbSwing = walking ? entity.walkAnimation.position(partial) : 0.0F;
                float limbSwingAmount = walking ? Math.min(1.0F, entity.walkAnimation.speed(partial)) : 0.0F;
                model.animate(entity, BiomassArmor.stageOf(stack), limbSwing, limbSwingAmount, entity.tickCount + partial);
                return model;
            }
        }
        return original;
    }
}
