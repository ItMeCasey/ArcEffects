package com.itmecasey.arceffects.script.modjs;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Gives ModJS startup and server scripts the {@code ArcEffects} global. ModJS is optional: everything here is reflection, and
 * without ModJS {@link #install} finds nothing and does nothing.
 *
 * <p>ModJS asks its binding providers for globals every time it builds a script scope, which is once for startup scripts and
 * again on every reload of server scripts. That is where the previous run's definitions and listeners are dropped.
 */
public final class ModJsBridge {
    private static final String SCRIPT = "com.itmecasey.modjs.script.";
    private static final String RHINO = "org.mozilla.javascript.";

    private ModJsBridge() {
    }

    /**
     * Call once, from the mod constructor.
     *
     * @param backend asked for only if ModJS is there, so nothing else loads without it
     * @return whether ModJS was found and the global registered
     */
    public static boolean install(Supplier<Backend> backend) {
        return install(backend, ModJsBridge.class.getClassLoader());
    }

    public static boolean install(Supplier<Backend> backend, ClassLoader loader) {
        Class<?> providerType, registry;
        try {
            providerType = Class.forName(SCRIPT + "BindingProvider", false, loader);
            registry = Class.forName(SCRIPT + "ExtraBindings", false, loader);
        } catch (ClassNotFoundException e) {
            return false;
        }
        Backend game = backend.get();
        try {
            InvocationHandler handler = new Provider(game, loader);
            Object provider = Proxy.newProxyInstance(loader, new Class<?>[] {providerType}, handler);
            registry.getMethod("register", providerType).invoke(null, provider);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            game.log("ArcEffects: ModJS is installed but Arc Effects could not add its script global: " + e);
            return false;
        }
    }

    private static final class Provider implements InvocationHandler {
        private final Backend backend;
        private final ClassLoader loader;

        Provider(Backend backend, ClassLoader loader) {
            this.backend = backend;
            this.loader = loader;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            switch (method.getName()) {
                case "toString":
                    return "Arc Effects script bindings";
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "equals":
                    return proxy == args[0];
                case "install":
                    bind(args[0], args[2]);
                    return null;
                default:
                    return null;
            }
        }

        private void bind(Object type, Object scope) {
            String name = type instanceof Enum<?> value ? value.name() : String.valueOf(type);
            // effects are played by the server and sent to players, so client scripts have no use for the global
            if (name.equals("CLIENT")) {
                return;
            }
            String owner = "modjs:" + name.toLowerCase(Locale.ROOT);
            try {
                backend.clear(owner);
                ScriptApi api = new ScriptApi(backend, owner, errorList(type), loader);
                Class<?> context = Class.forName(RHINO + "Context", false, loader);
                Class<?> scriptable = Class.forName(RHINO + "Scriptable", false, loader);
                Object wrapped = context.getMethod("javaToJS", Object.class, scriptable).invoke(null, api, scope);
                Class.forName(RHINO + "ScriptableObject", false, loader)
                        .getMethod("putProperty", scriptable, String.class, Object.class).invoke(null, scope, "ArcEffects", wrapped);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                backend.log("ArcEffects: could not add the ArcEffects global to " + name.toLowerCase(Locale.ROOT) + " scripts: " + e);
            }
        }

        /** ModJS's own error list, which {@code /modjs errors} prints and operators see when they join. */
        private Consumer<String> errorList(Object type) {
            try {
                Class<?> manager = Class.forName(SCRIPT + "ScriptManager", false, loader);
                Object of = manager.getMethod("of", Class.forName(SCRIPT + "ScriptType", false, loader)).invoke(null, type);
                Method add = manager.getMethod("addError", String.class);
                return line -> {
                    try {
                        add.invoke(of, line);
                    } catch (ReflectiveOperationException | RuntimeException ignored) {
                        // the log has it already
                    }
                };
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                return line -> {
                };
            }
        }
    }
}
