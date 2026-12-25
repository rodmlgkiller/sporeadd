package com.sporeadds.sporeaddsmod.client.layer;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Function;

/**
 * The eye glow: full bright like vanilla's eyes render type, but painted over what is under it instead of added to it,
 * so a glow pixel keeps its colour on skin as it does on the black of the eye.
 */
public abstract class EyeGlowRenderType extends RenderType {

    private static final Function<ResourceLocation, RenderType> GLOW = Util.memoize(texture -> create(
            "sporeadd_eye_glow", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_EYES_SHADER)
                    .setTextureState(new TextureStateShard(texture, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false)));

    private EyeGlowRenderType(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                              boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setup, clear);
    }

    public static RenderType of(ResourceLocation texture) {
        return GLOW.apply(texture);
    }
}
