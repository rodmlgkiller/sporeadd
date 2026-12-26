package com.sporeadds.sporeaddsmod.event;

import com.Harbinger.Spore.Sentities.Matriarch.Matriarch;
import com.sporeadds.sporeaddsmod.items.ScalpelItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/**
 * The Matriarch's parts refuse direct damage, so the Scalpel never "hurts" her and hurtEnemy never runs: her research
 * samples are taken from the swing itself.
 */
@EventBusSubscriber(modid = "sporeadd")
public final class MatriarchSampleHandler {
    private MatriarchSampleHandler() {
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Entity target = event.getTarget();
        Entity body = target instanceof PartEntity<?> part ? part.getParent() : target;
        if (body instanceof Matriarch matriarch) {
            ScalpelItem.sampleMatriarch(player, matriarch, target);
        }
    }
}
