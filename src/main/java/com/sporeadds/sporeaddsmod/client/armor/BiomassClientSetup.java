package com.sporeadds.sporeaddsmod.client.armor;

import com.sporeadds.sporeaddsmod.ModItems;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = "sporeadd", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class BiomassClientSetup {
    private BiomassClientSetup() {
    }

    private static Item[] armorItems() {
        return ModItems.BIOMASS_ARMOR.values().stream()
                .flatMap(pieces -> pieces.values().stream())
                .map(holder -> holder.get())
                .toArray(Item[]::new);
    }

    @SubscribeEvent
    public static void onClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new BiomassClientExtensions(), armorItems());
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
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new BiomassGlowLayer<>(renderer));
            }
        }
        EntityRenderer<?> stand = event.getRenderer(EntityType.ARMOR_STAND);
        if (stand instanceof ArmorStandRenderer renderer) {
            addToStand(renderer);
        }
    }

    private static <T extends net.minecraft.world.entity.decoration.ArmorStand> void addToStand(
            LivingEntityRenderer<net.minecraft.world.entity.decoration.ArmorStand, net.minecraft.client.model.ArmorStandArmorModel> renderer) {
        renderer.addLayer(new BiomassGlowLayer<>(renderer));
    }
}
