package com.itmecasey.arceffects.client;

/** Whether Iris (or Oculus) is installed and has a shader pack on. */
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

    /** The GL name of the pack's copy of the depth buffer from before glass and water were drawn, or -1 if it cannot be had. */
    static int solidDepth() {
        for (String name : new String[] {"net.irisshaders.iris.Iris", "net.coderbot.iris.Iris"}) {
            try {
                Class<?> iris = Class.forName(name);
                Object manager = iris.getMethod("getPipelineManager").invoke(null);
                Object pipeline = manager.getClass().getMethod("getPipelineNullable").invoke(manager);
                if (pipeline == null) {
                    return -1;
                }
                var field = pipeline.getClass().getDeclaredField("renderTargets");
                field.setAccessible(true);
                Object targets = field.get(pipeline);
                Object depth = targets.getClass().getMethod("getDepthTextureNoTranslucents").invoke(targets);
                if (depth == null) {
                    return -1;
                }
                return (Integer) depth.getClass().getMethod("getTextureId").invoke(depth);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                // not this one
            }
        }
        return -1;
    }

    public static boolean active() {
        try {
            return api != null && (Boolean) inUse.invoke(api);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}
