package com.sporeadds.sporeaddsmod.armor;

import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

@EventBusSubscriber(modid = "sporeadd", bus = EventBusSubscriber.Bus.GAME)
public final class BiomassArmorEvents {
    /** Spore's upgraded boots take this much off a fall; it checks its own item, so it is repeated for ours. */
    private static final float BOOTS_FALL_CUSHION = 25.0F;

    private BiomassArmorEvents() {
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity().getItemBySlot(EquipmentSlot.FEET).getItem() instanceof BiomassBootsItem) {
            event.setDistance(event.getDistance() - BOOTS_FALL_CUSHION);
        }
    }

    /** The power's armor is not loot: a piece thrown (creative) or dropped just falls apart. */
    @SubscribeEvent
    public static void onToss(ItemTossEvent event) {
        if (BiomassArmor.isPowerPiece(event.getEntity().getItem())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        event.getDrops().removeIf(drop -> BiomassArmor.isPowerPiece(drop.getItem()));
    }
}
