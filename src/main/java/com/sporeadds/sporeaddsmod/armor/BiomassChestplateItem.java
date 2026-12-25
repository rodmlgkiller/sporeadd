package com.sporeadds.sporeaddsmod.armor;

import com.Harbinger.Spore.Sitems.UpgradedInfectedExoskeleton;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

public class BiomassChestplateItem extends UpgradedInfectedExoskeleton.InfectedUpChestplate implements BiomassPiece {
    private final BiomassSet set;

    public BiomassChestplateItem(BiomassSet set) {
        this.set = set;
    }

    @Override
    public BiomassSet set() {
        return set;
    }

    /** No symbiosis from this armor. */
    @Override
    public void geteffect(LivingEntity entity) {
    }

    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean inner) {
        return BiomassArmor.texture(set, BiomassArmor.stageOf(stack));
    }

    /** The curse that locks the piece on is not shown: its glint would wash the armor's own colors purple. */
    @Override
    public boolean isFoil(ItemStack stack) {
        return BiomassArmor.hasOwnEnchantments(stack);
    }
}
