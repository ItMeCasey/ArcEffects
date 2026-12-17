package com.itmecasey.arceffects.client;

/** Whether Iris is installed and has a shader pack on. */
public final class ShaderPacks {
    private static Object api;
    private static java.lang.reflect.Method inUse;

    private ShaderPacks() {
    }

    static {
        try {
            Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            inUse = type.getMethod("isShaderPackInUse");
            api = type.getMethod("getInstance").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            // no Iris
        }
    }

    private static com.mojang.renderpearl.api.textures.GpuTexture depth;
    private static com.mojang.renderpearl.api.textures.GpuTextureView depthView;

    /** The pack's copy of the depth buffer from before glass and water were drawn, or null if it cannot be had. */
    public static com.mojang.renderpearl.api.textures.GpuTextureView solidDepth() {
        try {
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            Object manager = iris.getMethod("getPipelineManager").invoke(null);
            Object pipeline = manager.getClass().getMethod("getPipelineNullable").invoke(manager);
            if (pipeline == null) {
                return null;
            }
            var field = pipeline.getClass().getDeclaredField("renderTargets");
            field.setAccessible(true);
            Object targets = field.get(pipeline);
            var now = (com.mojang.renderpearl.api.textures.GpuTexture) targets.getClass().getMethod("getDepthTextureNoTranslucents").invoke(targets);
            if (now == null || now.isClosed()) {
                return null;
            }
            if (now != depth) {
                if (depthView != null) {
                    depthView.close();
                }
                depth = now;
                depthView = com.mojang.blaze3d.systems.RenderSystem.getDevice().createTextureView(now);
            }
            return depthView;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    public static boolean active() {
        try {
            return api != null && (Boolean) inUse.invoke(api);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}
