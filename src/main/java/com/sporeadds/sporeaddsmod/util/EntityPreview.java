package com.sporeadds.sporeaddsmod.util;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;

/** Keeps the pre-1.21 "feet position + mouse offset" call style for the inventory-style entity previews. */
public final class EntityPreview {

    private static final float Y_OFFSET = 0.0625F;
    /** Half the side of the box handed to vanilla: wider than any screen, so nothing is cut off (1.20.1 did not). */
    private static final int NO_CLIP = 10000;

    private EntityPreview() {
    }

    /**
     * @param centerX  horizontal centre of the preview
     * @param feetY    y of the entity's feet
     * @param relMouseX centre minus mouse x (how far the mouse is from the preview), as the old API took it
     * @param relMouseY feet minus mouse y
     */
    public static void renderFollowsMouse(GuiGraphics graphics, int centerX, int feetY, int scale,
                                          float relMouseX, float relMouseY, LivingEntity entity) {
        int centerY = Math.round(feetY - (entity.getBbHeight() / 2.0F + Y_OFFSET) * scale);
        // 1.21 draws the entity in the middle of a box and clips whatever leaves it: an empty box showed nothing at all.
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, centerX - NO_CLIP, centerY - NO_CLIP,
                centerX + NO_CLIP, centerY + NO_CLIP, scale, Y_OFFSET, centerX - relMouseX, centerY - relMouseY, entity);
    }
}
