package com.itmecasey.arceffects.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;

/** Additive glow and normal-blend shade. Neither writes depth, so soft edges do not cut notches in each other. */
public final class RenderTypes {
    public static final RenderType SKY = States.create("sky", 0);
    public static final RenderType SHADE = States.create("shade", 1);
    public static final RenderType GLOW = States.create("glow", 2);
    public static final RenderType OCCLUDER = States.create("occluder", 3);

    private RenderTypes() {
    }

    /** Nothing to register: a render type needs no list on this version. */
    public static void register() {
    }

    /** Opens the protected render states of vanilla. */
    private static final class States extends RenderType {
        private States() {
            super("arceffects", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1536, false, false, () -> { }, () -> { });
        }

        static RenderType create(String name, int kind) {
            var state = RenderType.CompositeState.builder()
                    .setShaderState(kind == 0 ? POSITION_COLOR_SHADER : RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(kind == 2 ? LIGHTNING_TRANSPARENCY : TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(kind == 3 ? DEPTH_WRITE : COLOR_WRITE)
                    .setCullState(kind == 0 ? CULL : NO_CULL)
                    .setOutputState(WEATHER_TARGET);
            return RenderType.create("arceffects_" + name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1536, false, kind != 3,
                    state.createCompositeState(false));
        }
    }
}
