package com.sporeadds.sporeaddsmod.armor;

import com.Harbinger.Spore.Sitems.BaseWeapons.SporeArmorData;
import com.Harbinger.Spore.Sitems.BaseWeapons.SporeArmorMutations;
import com.Harbinger.Spore.core.Sitems;
import com.sporeadds.sporeaddsmod.ModItems;
import com.sporeadds.sporeaddsmod.util.EnchantUtil;
import com.sporeadds.sporeaddsmod.util.ItemNbt;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * The stacks of the power's Biomass Armor. A piece the power puts on carries a mark (so only those are ever taken off or
 * deleted: a piece the player got some other way, or their own armor, is left alone) and its break stage, which the
 * client draws (0 intact .. 3 falling apart) and which follows the Armor HP.
 */
public final class BiomassArmor {
    public static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    public static final int STAGES = 4;

    private static final String TAG_POWER = "SporeAddsPowerArmor";
    private static final String TAG_STAGE = "SporeAddsArmorStage";

    private BiomassArmor() {
    }

    public static ResourceLocation texture(BiomassSet set, int stage) {
        return ResourceLocation.fromNamespaceAndPath("sporeadd", "textures/armor/" + set.id() + "_biomass_" + stage + ".png");
    }

    /** Only the parts of that texture that glow (caustic and abyssal), drawn full bright over the armor. */
    public static ResourceLocation glowTexture(BiomassSet set, int stage) {
        return ResourceLocation.fromNamespaceAndPath("sporeadd", "textures/armor/" + set.id() + "_biomass_glow_" + stage + ".png");
    }

    public static Item item(BiomassSet set, EquipmentSlot slot) {
        return ModItems.BIOMASS_ARMOR.get(set).get(slot).get();
    }

    public static ItemStack create(HolderLookup.Provider registries, BiomassSet set, EquipmentSlot slot, int stage) {
        ItemStack stack = new ItemStack(item(set, slot));
        EnchantUtil.add(stack, registries, Enchantments.BINDING_CURSE, 1);
        stack.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
        if (set == BiomassSet.ABYSSAL && stack.getItem() instanceof SporeArmorData armorData) {
            // The same swimming bonus Spore's drowned reagents give its armor.
            armorData.setVariant(SporeArmorMutations.DROWNED, stack);
        }
        CompoundTag tag = ItemNbt.getOrCreateTag(stack);
        tag.putBoolean(TAG_POWER, true);
        tag.putInt(TAG_STAGE, stage);
        return stack;
    }

    /** true for a Biomass Armor piece the power put on. */
    public static boolean isPowerPiece(ItemStack stack) {
        if (!(stack.getItem() instanceof BiomassPiece)) {
            return false;
        }
        CompoundTag tag = ItemNbt.getTag(stack);
        return tag != null && tag.getBoolean(TAG_POWER);
    }

    /** A piece the power put on before it had its own items: an unbreakable, binding-cursed Spore upgraded part. */
    public static boolean isLegacyPiece(ItemStack stack) {
        boolean spore = stack.is(Sitems.INF_UP_HELMET.get()) || stack.is(Sitems.INF_UP_CHESTPLATE.get())
                || stack.is(Sitems.INF_UP_PANTS.get()) || stack.is(Sitems.INF_UP_BOOTS.get());
        return spore && stack.has(DataComponents.UNBREAKABLE)
                && EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    /** A power piece as worn: new ones and the old Spore ones. */
    public static boolean isWornPowerPiece(ItemStack stack) {
        return isPowerPiece(stack) || isLegacyPiece(stack);
    }

    /** true if the piece was enchanted beyond the binding curse the power puts on it. */
    public static boolean hasOwnEnchantments(ItemStack stack) {
        return stack.getTagEnchantments().keySet().stream().anyMatch(e -> !e.is(Enchantments.BINDING_CURSE));
    }

    public static int stageOf(ItemStack stack) {
        CompoundTag tag = ItemNbt.getTag(stack);
        return tag == null ? 0 : Mth.clamp(tag.getInt(TAG_STAGE), 0, STAGES - 1);
    }

    public static void setStage(ItemStack stack, int stage) {
        if (stageOf(stack) != stage) {
            ItemNbt.getOrCreateTag(stack).putInt(TAG_STAGE, stage);
        }
    }

    /**
     * Break stage for an Armor HP: 0 above 75 %, 1 above 50 %, 2 above 25 %, 3 below. Repairing needs 2 % more than
     * the threshold, so a hit and the regeneration cannot flicker the look back and forth.
     */
    public static int stageFor(int hp, int maxHp, int current) {
        double ratio = hp / (double) Math.max(1, maxHp);
        int stage = stageAt(ratio);
        return stage < current ? Math.min(current, stageAt(ratio - 0.02)) : stage;
    }

    private static int stageAt(double ratio) {
        return ratio > 0.75 ? 0 : ratio > 0.5 ? 1 : ratio > 0.25 ? 2 : 3;
    }

    /** Takes every power piece off the player: from the armor slots (old Spore ones too) and anywhere else they carry. */
    public static void removeFrom(Player player) {
        for (EquipmentSlot slot : SLOTS) {
            if (isWornPowerPiece(player.getItemBySlot(slot))) {
                player.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        player.getInventory().clearOrCountMatchingItems(BiomassArmor::isPowerPiece, -1, player.inventoryMenu.getCraftSlots());
    }
}
