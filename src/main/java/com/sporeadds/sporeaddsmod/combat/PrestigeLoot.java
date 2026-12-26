package com.sporeadds.sporeaddsmod.combat;

import com.sporeadds.sporeaddsmod.config.ScientistConfig;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** The prestige loot of a weak point kill: the same drops, multiplied (scientist.prestige.loot_multiplier). */
public final class PrestigeLoot {
    private PrestigeLoot() {
    }

    /**
     * The drops multiplied, in whole stacks at most: a Spore corpse slot silently throws away whatever goes over the
     * stack limit, so an oversized stack would lose part of the reward.
     */
    public static List<ItemStack> multiply(List<ItemStack> drops) {
        double multiplier = ScientistConfig.prestigeLootMultiplier();
        List<ItemStack> boosted = new ArrayList<>();
        for (ItemStack stack : drops) {
            int left = (int) Math.round(stack.getCount() * multiplier);
            while (left > 0) {
                int size = Math.min(left, stack.getMaxStackSize());
                boosted.add(stack.copyWithCount(size));
                left -= size;
            }
        }
        return boosted;
    }
}
