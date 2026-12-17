package com.itmecasey.arceffects.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;

/** Additive glow and normal-blend shade. Neither writes depth, so soft edges do not cut notches in each other. */
public final class RenderTypes {
    public static final RenderType SKY = States.create("sky", 0);
    public static final RenderType SHADE = States.create("shade", 1);
    public static final RenderType GLOW = States.create("glow", 2);
    public static final RenderType OCCLUDER = States.create("occluder", 3);

    private RenderTypes() {
    }

    /** The same four for Arc Effects' shader, in the order sky, shade, glow, occluder. */
    static RenderType[] soft(java.util.function.Supplier<ShaderInstance> shader) {
        return new RenderType[] {States.soft("sky", 0, shader), States.soft("shade", 1, shader), States.soft("glow", 2, shader),
                States.soft("occluder", 3, shader)};
    }

    /** Nothing to register: a render type needs no list on this version. */
    public static void register() {
    }

    /** Opens the protected render states of vanilla. */
    private static final class States extends RenderType {
        private States() {
            super("arceffects", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1536, false, false, () -> { }, () -> { });
        }

        static RenderType soft(String name, int kind, java.util.function.Supplier<ShaderInstance> shader) {
            return make("soft_" + name, kind, new ShaderStateShard(shader), DefaultVertexFormat.NEW_ENTITY);
        }

        static RenderType create(String name, int kind) {
            return make(name, kind, kind == 0 ? POSITION_COLOR_SHADER : RENDERTYPE_LIGHTNING_SHADER, DefaultVertexFormat.POSITION_COLOR);
        }

        private static RenderType make(String name, int kind, ShaderStateShard shader, VertexFormat format) {
            var state = RenderType.CompositeState.builder()
                    .setShaderState(shader)
                    .setTransparencyState(kind == 2 ? LIGHTNING_TRANSPARENCY : TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(kind == 3 ? DEPTH_WRITE : COLOR_WRITE)
                    .setCullState(CULL)
                    .setOutputState(WEATHER_TARGET);
            return RenderType.create("arceffects_" + name, format, VertexFormat.Mode.QUADS, 1536, false, false,
                    state.createCompositeState(false));
        }
    }
}
