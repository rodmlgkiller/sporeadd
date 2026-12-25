package com.sporeadds.sporeaddsmod.client.gui;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.sporeadds.sporeaddsmod.PlayerData.PlayerData;
import com.sporeadds.sporeaddsmod.PlayerData.PlayerDataProvider;
import com.sporeadds.sporeaddsmod.PlayerData.SporeIdentifierProvider;
import com.sporeadds.sporeaddsmod.client.SporeKeyMapping;
import com.sporeadds.sporeaddsmod.client.layer.KommandantEyeLayer;
import com.sporeadds.sporeaddsmod.network.NetworkHandle;
import com.sporeadds.sporeaddsmod.network.SetEyesPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;

/**
 * The eyes of a Kommandant, picked by looking: the player's avatar (drag to turn it) and the four base and four glow
 * patterns of /eyes, each shown on the player's own face. Opened from the portrait button of the H menu.
 */
public class EyeVisualizerScreen extends Screen {

    private static final int PANEL_W = 308, PANEL_H = 200;
    /** The preview box, relative to the panel. */
    private static final int VIEW_X = 8, VIEW_Y = 20, VIEW_W = 140, VIEW_H = 150;
    private static final int PATTERNS_X = 156;

    private int left, top;
    private float yaw, pitch;
    private boolean closeUp = true;
    private boolean helmet = true;
    private boolean dragging;

    public EyeVisualizerScreen() {
        super(Component.translatable("gui.sporeadd.eyes.title"));
    }

    @Override
    protected void init() {
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;
        for (int pattern = 1; pattern <= 4; pattern++) {
            int x = left + PATTERNS_X + (pattern - 1) * 37;
            addRenderableWidget(new PatternButton(x, top + 36, pattern, false));
            addRenderableWidget(new PatternButton(x, top + 92, pattern, true));
        }
        addRenderableWidget(Button.builder(viewLabel(), button -> {
            closeUp = !closeUp;
            button.setMessage(viewLabel());
        }).bounds(left + VIEW_X, top + 175, 68, 18).build());
        addRenderableWidget(Button.builder(helmetLabel(), button -> {
            helmet = !helmet;
            button.setMessage(helmetLabel());
        }).bounds(left + VIEW_X + 72, top + 175, 68, 18).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
                .bounds(left + PATTERNS_X, top + 175, 70, 18).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> minecraft.setScreen(null))
                .bounds(left + PATTERNS_X + 73, top + 175, 70, 18).build());
    }

    private Component viewLabel() {
        return Component.translatable(closeUp ? "gui.sporeadd.eyes.view_face" : "gui.sporeadd.eyes.view_body");
    }

    private Component helmetLabel() {
        return Component.translatable(helmet ? "gui.sporeadd.eyes.helmet_shown" : "gui.sporeadd.eyes.helmet_hidden");
    }

    /** The subclass's colour, for the frame and the chosen pattern. */
    static int accent(AbstractClientPlayer player) {
        String subclass = player.getCapability(SporeIdentifierProvider.SPORE_IDENTIFIER)
                .resolve().map(data -> data.getSubclass()).orElse("none");
        return switch (subclass == null ? "none" : subclass.toLowerCase(java.util.Locale.ROOT)) {
            case "caustic" -> 0xFF4FD83A;
            case "abyssal" -> 0xFF2F9FE0;
            case "gluttonous" -> 0xFFE0A020;
            default -> 0xFFC0203C;
        };
    }

    /** The player's face as seen from the front, with those eyes. */
    static void drawFace(GuiGraphics g, int x, int y, int size, AbstractClientPlayer player, int base, int glow) {
        ResourceLocation skin = player.getSkinTextureLocation();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        face(g, skin, x, y, size, 8);
        face(g, skin, x, y, size, 40); // the hat layer
        face(g, KommandantEyeLayer.getBaseTexture(base), x, y, size, 8);
        // The glow is added on top, as the eyes render type does in the world.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        face(g, KommandantEyeLayer.glowTexture(glow, player), x, y, size, 8);
        RenderSystem.defaultBlendFunc();
    }

    private static void face(GuiGraphics g, ResourceLocation texture, int x, int y, int size, int u) {
        g.blit(texture, x, y, size, size, u, 8.0F, 8, 8, 64, 64);
    }

    private void apply(int base, int glow) {
        PlayerData data = PlayerDataProvider.get(minecraft.player);
        data.setEyeBaseType(base);
        data.setEyeGlowType(glow);
        NetworkHandle.INSTANCE.sendToServer(new SetEyesPacket(base, glow));
    }

    private void renderPanel(GuiGraphics g) {
        int accent = minecraft.player == null ? 0xFFC0203C : accent(minecraft.player);
        g.fill(left - 2, top - 2, left + PANEL_W + 2, top + PANEL_H + 2, 0xFF0E0806);
        g.fill(left - 1, top - 1, left + PANEL_W + 1, top + PANEL_H + 1, accent);
        g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xFF2A1D17);
        g.fill(left + VIEW_X - 1, top + VIEW_Y - 1, left + VIEW_X + VIEW_W + 1, top + VIEW_Y + VIEW_H + 1, 0xFF4A362C);
        g.fill(left + VIEW_X, top + VIEW_Y, left + VIEW_X + VIEW_W, top + VIEW_Y + VIEW_H, 0xFF140D0A);
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        renderPanel(g);
        super.render(g, mouseX, mouseY, partialTick);
        if (minecraft.player == null) {
            return;
        }
        g.drawCenteredString(font, title, left + PANEL_W / 2, top + 6, 0xFFFFFF);
        g.drawString(font, Component.translatable("gui.sporeadd.eyes.base"), left + PATTERNS_X, top + 23, 0xD8C8B8);
        g.drawString(font, Component.translatable("gui.sporeadd.eyes.glow"), left + PATTERNS_X, top + 79, 0xD8C8B8);
        g.drawWordWrap(font, Component.translatable("gui.sporeadd.eyes.drag"), left + PATTERNS_X, top + 138, 143, 0x8C7C70);
        renderAvatar(g, left + VIEW_X, top + VIEW_Y, left + VIEW_X + VIEW_W, top + VIEW_Y + VIEW_H);
    }

    /** The avatar in the box, turned as dragged: the player entity itself, posed for this one frame. */
    private void renderAvatar(GuiGraphics g, int x0, int y0, int x1, int y1) {
        AbstractClientPlayer player = minecraft.player;
        float bodyRot = player.yBodyRot, yRot = player.getYRot(), xRot = player.getXRot();
        float headRot = player.yHeadRot, headRotO = player.yHeadRotO;
        ItemStack worn = player.getInventory().armor.get(3);
        player.yBodyRot = 180.0F + yaw;
        player.setYRot(180.0F + yaw);
        player.setXRot(0.0F);
        player.yHeadRot = player.getYRot();
        player.yHeadRotO = player.getYRot();
        if (!helmet) {
            player.getInventory().armor.set(3, ItemStack.EMPTY);
        }

        // The head (or the middle of the body) stays in the middle of the box while the avatar tips.
        float middle = (closeUp ? 1.66F : 0.95F) * Mth.cos(pitch * Mth.DEG_TO_RAD);
        Quaternionf upright = new Quaternionf().rotateZ(Mth.PI);
        Quaternionf tilt = new Quaternionf().rotateX(pitch * Mth.DEG_TO_RAD);
        upright.mul(tilt);
        g.enableScissor(x0, y0, x1, y1);
        try {
            int scale = closeUp ? 118 : 64;
            // The entity's feet go at the given point: below the middle of the box by the height that must show there.
            InventoryScreen.renderEntityInInventory(g, (x0 + x1) / 2, Math.round((y0 + y1) / 2.0F + middle * scale),
                    scale, upright, tilt, player);
        } finally {
            g.disableScissor();
            player.getInventory().armor.set(3, worn);
            player.yBodyRot = bodyRot;
            player.setYRot(yRot);
            player.setXRot(xRot);
            player.yHeadRot = headRot;
            player.yHeadRotO = headRotO;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseX >= left + VIEW_X && mouseX < left + VIEW_X + VIEW_W
                && mouseY >= top + VIEW_Y && mouseY < top + VIEW_Y + VIEW_H) {
            dragging = true;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging) {
            yaw = Mth.wrapDegrees(yaw - (float) dragX * 2.0F);
            pitch = Mth.clamp(pitch - (float) dragY * 0.6F, -30.0F, 30.0F);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (SporeKeyMapping.OPEN_MENU.isActiveAndMatches(InputConstants.getKey(keyCode, scanCode))) {
            minecraft.setScreen(null);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Back to the ability menu. */
    @Override
    public void onClose() {
        SporeAbilitySelector selector = SporeAbilitySelector.getInstance();
        minecraft.setScreen(selector != null ? selector : new SporeAbilitySelector());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** The H menu's button: the player's face with its eyes, which opens this screen. */
    public static class Portrait extends ButtonArea {
        public static final int SIZE = 48;

        public Portrait(int x, int y) {
            super(x, y, SIZE, SIZE, () -> Minecraft.getInstance().setScreen(new EyeVisualizerScreen()));
        }

        @Override
        protected void renderWidget(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            AbstractClientPlayer player = Minecraft.getInstance().player;
            if (player == null) {
                return;
            }
            PlayerData data = PlayerDataProvider.get(player);
            g.fill(getX(), getY(), getX() + SIZE, getY() + SIZE, 0xFF0E0806);
            g.fill(getX() + 1, getY() + 1, getX() + SIZE - 1, getY() + SIZE - 1, isHovered() ? 0xFFF0E8E0 : accent(player));
            g.fill(getX() + 3, getY() + 3, getX() + SIZE - 3, getY() + SIZE - 3, 0xFF2A1D17);
            drawFace(g, getX() + 4, getY() + 4, SIZE - 8, player, data.getEyeBaseType(), data.getEyeGlowType());
        }
    }

    /** One pattern, shown on the player's face together with the other layer as it is now. */
    private class PatternButton extends AbstractWidget {
        private final int pattern;
        private final boolean glow;

        PatternButton(int x, int y, int pattern, boolean glow) {
            super(x, y, 32, 32, Component.translatable(glow ? "gui.sporeadd.eyes.glow_n" : "gui.sporeadd.eyes.base_n", pattern));
            this.pattern = pattern;
            this.glow = glow;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void renderWidget(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (minecraft.player == null) {
                return;
            }
            PlayerData data = PlayerDataProvider.get(minecraft.player);
            boolean chosen = pattern == (glow ? data.getEyeGlowType() : data.getEyeBaseType());
            int frame = chosen ? accent(minecraft.player) : isHoveredOrFocused() ? 0xFFF0E8E0 : 0xFF5A453A;
            g.fill(getX() - 2, getY() - 2, getX() + width + 2, getY() + height + 2, frame);
            g.fill(getX() - (chosen ? 0 : 1), getY() - (chosen ? 0 : 1), getX() + width + (chosen ? 0 : 1),
                    getY() + height + (chosen ? 0 : 1), 0xFF140D0A);
            drawFace(g, getX(), getY(), width, minecraft.player,
                    glow ? data.getEyeBaseType() : pattern, glow ? pattern : data.getEyeGlowType());
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            PlayerData data = PlayerDataProvider.get(minecraft.player);
            apply(glow ? data.getEyeBaseType() : pattern, glow ? pattern : data.getEyeGlowType());
        }

        @Override
        protected void updateWidgetNarration(@NotNull NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
