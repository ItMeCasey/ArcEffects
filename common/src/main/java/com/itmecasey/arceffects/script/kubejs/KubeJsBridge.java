package com.itmecasey.arceffects.script.kubejs;

import com.itmecasey.arceffects.script.modjs.Backend;
import com.itmecasey.arceffects.script.modjs.ScriptApi;
import java.lang.reflect.InvocationTargetException;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Gives KubeJS startup and server scripts the {@code ArcEffects} global, the same object ModJS scripts get. The KubeJS plugin
 * ({@code common/src/kubejs6} and {@code kubejs7}, compiled only into the builds KubeJS exists for) calls {@link #bind}; nothing
 * here needs KubeJS or its Rhino on the classpath.
 */
public final class KubeJsBridge {
    private static final String RHINO = "dev.latvian.mods.rhino.";

    private KubeJsBridge() {
    }

    private static String owner(String type) {
        return "kubejs:" + type.toLowerCase(Locale.ROOT);
    }

    /** Call right before KubeJS runs the scripts of a type: drops what their previous run defined and listened to. */
    public static void reloading(Backend backend, String type) {
        backend.clear(owner(type));
    }

    /**
     * Call when KubeJS builds the bindings of a script context. KubeJS 7 and 8 make a context for every thread that touches
     * scripts, without running the scripts again, so this must not drop anything: that is {@link #reloading}.
     *
     * @param type the name of KubeJS's script type
     * @param context the {@code dev.latvian.mods.rhino.Context} the scripts will run in
     * @param add puts a global into the scripts' scope
     * @param errorList KubeJS's console for this script type, which {@code /kubejs errors} prints
     */
    public static void bind(Backend backend, String type, Object context, BiConsumer<String, Object> add, Consumer<String> errorList) {
        String name = type.toLowerCase(Locale.ROOT);
        // effects are played by the server and sent to players, so client scripts have no use for the global
        if (name.equals("client")) {
            return;
        }
        try {
            add.accept("ArcEffects", new ScriptApi(backend, owner(type), errorList, new Rhino(context)));
        } catch (RuntimeException | LinkageError e) {
            backend.log("ArcEffects: could not add the ArcEffects global to " + name + " scripts: " + e);
        }
    }

    private record Rhino(Object context) implements ScriptApi.Engine {
        @Override
        @SuppressWarnings("unchecked")
        public Consumer<Object> callback(Object function) {
            try {
                Class<?> type = contextClass();
                try {
                    // KubeJS 6
                    return (Consumer<Object>) type.getMethod("jsToJava", type, Object.class, Class.class).invoke(null, context, function, Consumer.class);
                } catch (NoSuchMethodException e) {
                    // KubeJS 7 and 8 describe the wanted type with a TypeInfo
                    Class<?> info = Class.forName(RHINO + "type.TypeInfo", false, type.getClassLoader());
                    Object consumer = info.getMethod("of", Class.class).invoke(null, Consumer.class);
                    return (Consumer<Object>) type.getMethod("jsToJava", Object.class, info).invoke(context, function, consumer);
                }
            } catch (InvocationTargetException e) {
                throw new IllegalStateException("the script engine would not take the function: " + e.getCause(), e.getCause());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("the script engine would not take the function: " + e, e);
            }
        }

        @Override
        public String location() {
            try {
                Class<?> type = contextClass();
                int[] line = new int[1];
                Object file = type.getMethod("getSourcePositionFromStack", type, int[].class).invoke(null, context, line);
                if (file != null && !file.toString().isEmpty()) {
                    String path = file.toString();
                    path = path.substring(Math.max(path.lastIndexOf('/'), Math.max(path.lastIndexOf('\\'), path.lastIndexOf(':'))) + 1);
                    return " (" + path + " line " + line[0] + ")";
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                // no script running on this thread
            }
            return "";
        }

        private Class<?> contextClass() throws ClassNotFoundException {
            return Class.forName(RHINO + "Context", false, context.getClass().getClassLoader());
        }
    }
}
