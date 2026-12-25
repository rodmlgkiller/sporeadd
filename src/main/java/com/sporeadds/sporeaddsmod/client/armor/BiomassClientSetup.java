package com.sporeadds.sporeaddsmod.client.armor;

import com.sporeadds.sporeaddsmod.ModItems;
import net.minecraft.client.model.ArmorStandArmorModel;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = "sporeadd", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BiomassClientSetup {
    private BiomassClientSetup() {
    }

    private static Item[] armorItems() {
        return ModItems.BIOMASS_ARMOR.values().stream()
                .flatMap(pieces -> pieces.values().stream())
                .map(RegistryObject::get)
                .toArray(Item[]::new);
    }

    /** Spore tints every armor it knows of by its mutation color; ours already has its colors in the textures. */
    @SubscribeEvent
    public static void onItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> -1, armorItems());
    }

    @SubscribeEvent
    public static void onReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> BiomassArmorModels.clear());
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            LivingEntityRenderer<?, ?> renderer = event.getSkin(skin);
            if (renderer instanceof PlayerRenderer player) {
                player.addLayer(new BiomassGlowLayer<>(player));
            }
        }
        LivingEntityRenderer<?, ?> stand = event.getRenderer(EntityType.ARMOR_STAND);
        if (stand instanceof ArmorStandRenderer armorStand) {
            addToStand(armorStand);
        }
    }

    private static void addToStand(LivingEntityRenderer<ArmorStand, ArmorStandArmorModel> renderer) {
        renderer.addLayer(new BiomassGlowLayer<>(renderer));
    }
}
