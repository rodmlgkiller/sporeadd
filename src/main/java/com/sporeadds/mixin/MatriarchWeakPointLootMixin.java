package com.sporeadds.mixin;

import com.Harbinger.Spore.Sentities.Matriarch.Matriarch;
import com.sporeadds.sporeaddsmod.combat.PrestigeLoot;
import com.sporeadds.sporeaddsmod.combat.WeakPointPrestigeLootHandler;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Double loot for a Prestiged Matriarch killed through a weak point. She skips the death drops the other loot mixins
 * hook: her corpse pieces are filled from this list when her death animation ends.
 */
@Mixin(value = Matriarch.class, remap = false)
public abstract class MatriarchWeakPointLootMixin {

    @Inject(method = "getDroppedItems", at = @At("RETURN"), cancellable = true, remap = false)
    private void sporeadd$doubleDroppedItems(CallbackInfoReturnable<List<ItemStack>> cir) {
        Matriarch self = (Matriarch) (Object) this;
        if (!self.getPersistentData().getBoolean(WeakPointPrestigeLootHandler.MATRIARCH_PRESTIGE_LOOT)) return;
        cir.setReturnValue(PrestigeLoot.multiply(cir.getReturnValue()));
    }
}
