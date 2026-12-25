package com.sporeadds.sporeaddsmod.client.armor;

import com.sporeadds.sporeaddsmod.armor.BiomassArmor;
import com.sporeadds.sporeaddsmod.armor.BiomassPiece;
import com.sporeadds.sporeaddsmod.client.ClientCamouflageState;
import com.sporeadds.sporeaddsmod.particles.SporeaddParticleTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Idle drops falling off worn armor (acid, brine, bile, blood); a damaged armor leaks more. */
@Mod.EventBusSubscriber(modid = "sporeadd", value = Dist.CLIENT)
public final class BiomassDrips {
    private BiomassDrips() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) {
            return;
        }
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        RandomSource random = mc.level.random;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isInvisible() || living.isSpectator()
                    || living.isVisuallySwimming() || living.isFallFlying() || living.distanceToSqr(camera) > 32 * 32
                    || (entity == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson())
                    || ClientCamouflageState.isCamouflaged(entity.getId())) {
                continue;
            }
            for (EquipmentSlot slot : BiomassArmor.SLOTS) {
                ItemStack stack = living.getItemBySlot(slot);
                if (stack.getItem() instanceof BiomassPiece piece) {
                    drip(mc, living, piece, slot, BiomassArmor.stageOf(stack), random);
                }
            }
        }
    }

    private static void drip(Minecraft mc, LivingEntity entity, BiomassPiece piece, EquipmentSlot slot, int stage, RandomSource random) {
        BiomassModelData data = BiomassArmorModels.data(piece.set());
        if (data == null) {
            return;
        }
        float scale = entity instanceof Player ? 0.9375F : 1.0F; // the player model is drawn a bit smaller
        for (BiomassModelData.Drip point : data.drips().getOrDefault(slot, java.util.List.of())) {
            if (random.nextInt(90 - 20 * stage) != 0) {
                continue;
            }
            // Model space to the world: mirrored x, y down from the neck (24 px up, 1.501 blocks), turned with the body.
            Vec3 local = new Vec3(-point.x() / 16.0, 1.501 - point.y() / 16.0, point.z() / 16.0).scale(scale);
            Vec3 at = entity.position().add(local.yRot((180.0F - entity.yBodyRot) * ((float) Math.PI / 180.0F)));
            mc.level.addParticle(SporeaddParticleTypes.ARMOR_DRIP.get(piece.set()).get(), at.x, at.y, at.z, 0.0, 0.0, 0.0);
        }
    }
}
