package com.itmecasey.arceffects.script.modjs;

import com.itmecasey.arceffects.script.Problem;
import java.lang.reflect.InvocationTargetException;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * The {@code ArcEffects} global that scripts see (docs/scripting.md). One instance per script type, made fresh on every
 * reload. Nothing here throws into the script for a mistake in what was passed: the mistake is logged in plain words with the
 * script's file and line, shown in the script engine's error list, and the call returns false or an empty result.
 *
 * <p>Parameters are {@code Object} on purpose, so a wrong argument gets a message from here instead of the script engine's
 * "can't find method". No signature may mention a Minecraft class: script engines inspect them on dedicated servers.
 */
public final class ScriptApi {
    private static final int MAX_REPORTS = 256;

    private final Backend backend;
    private final String owner;
    private final Consumer<String> errorList;
    private final ClassLoader loader;
    private Engine engine;
    private final Set<String> reported = ConcurrentHashMap.newKeySet();
    private java.util.function.Supplier<String> locator = this::rhinoLocation;

    /**
     * @param owner who the definitions and listeners belong to, such as {@code modjs:server}
     * @param errorList where the script engine shows errors to pack makers, besides the log
     * @param loader a class loader that can see the script engine's {@code org.mozilla.javascript}
     */
    public ScriptApi(Backend backend, String owner, Consumer<String> errorList, ClassLoader loader) {
        this.backend = backend;
        this.owner = owner;
        this.errorList = errorList;
        this.loader = loader;
    }

    /** What a script engine other than Mozilla's Rhino has to do itself. */
    public interface Engine {
        /** A script function as a Java callback. */
        Consumer<Object> callback(Object function);

        /** " (boom.js line 12)" for the script line that is running, or "". */
        String location();
    }

    /** For a script engine other than Mozilla's Rhino. */
    public ScriptApi(Backend backend, String owner, Consumer<String> errorList, Engine engine) {
        this(backend, owner, errorList, ScriptApi.class.getClassLoader());
        this.engine = engine;
    }

    Backend backend() {
        return backend;
    }

    /** For a script engine other than Rhino: how to say which script line is running, such as " (boom.zs line 12)". */
    public ScriptApi locatedBy(java.util.function.Supplier<String> locator) {
        this.locator = locator;
        return this;
    }

    /** For a bridge that has to read something (JSON text, say) before it can make the call. */
    public void reportProblem(String method, Throwable error) {
        report(method, error);
    }

    private String location() {
        return engine != null ? engine.location() : locator.get();
    }

    // playing

    public PlayCall play(Object effect) {
        return new PlayCall(this, effect);
    }

    /** Stops every effect from datapacks and scripts, and says how many there were. */
    public int stop() {
        return stopping(null);
    }

    /** Stops every play of one effect id, or one play if given what {@code start()} returned. Says how many were stopped. */
    public int stop(Object what) {
        Object value = JsValues.unwrap(what);
        if (value instanceof ScriptHandle handle) {
            return handle.stop() ? 1 : 0;
        }
        if (value instanceof CharSequence) {
            return stopping(value.toString());
        }
        report("stop", new IllegalArgumentException("give an effect id or what start() returned; got " + JsValues.describe(value)));
        return 0;
    }

    private int stopping(String effect) {
        try {
            return backend.stopAll(effect);
        } catch (RuntimeException | LinkageError e) {
            report("stop", e);
            return 0;
        }
    }

    // definitions

    public boolean define(Object id, Object effect) {
        return definition("define", id, effect, false);
    }

    public boolean define(Object id) {
        return define(id, null);
    }

    public boolean trigger(Object id) {
        return trigger(id, null);
    }

    public boolean trigger(Object id, Object trigger) {
        return definition("trigger", id, trigger, true);
    }

    @SuppressWarnings("unchecked")
    private boolean definition(String method, Object rawId, Object raw, boolean trigger) {
        Object id = JsValues.unwrap(rawId);
        String call = method + "('" + id + "')";
        try {
            if (!(id instanceof CharSequence)) {
                call = method;
                throw new IllegalArgumentException("the first thing is the id, such as 'mypack:boom'; got " + JsValues.describe(id));
            }
            Object value = JsValues.plain(raw);
            if (!(value instanceof Map)) {
                throw new IllegalArgumentException("the second thing is " + (trigger ? "the trigger, such as {on: 'item_use', play: 'mypack:boom'}"
                        : "the effect, such as {preset: 'explosion'} or {layers: [...]}") + "; got " + JsValues.describe(value));
            }
            if (trigger) {
                backend.trigger(owner, id.toString(), (Map<String, Object>) value);
            } else {
                backend.define(owner, id.toString(), (Map<String, Object>) value);
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            report(call, e);
            return false;
        }
    }

    public boolean removeEffect(Object id) {
        return byId("removeEffect", id, key -> backend.removeEffect(owner, key));
    }

    public boolean removeTrigger(Object id) {
        return byId("removeTrigger", id, key -> backend.removeTrigger(owner, key));
    }

    public boolean disableEffect(Object id) {
        return byId("disableEffect", id, key -> {
            backend.disableEffect(owner, key);
            return true;
        });
    }

    public boolean disableTrigger(Object id) {
        return byId("disableTrigger", id, key -> {
            backend.disableTrigger(owner, key);
            return true;
        });
    }

    private interface ById {
        boolean run(String id);
    }

    private boolean byId(String method, Object rawId, ById action) {
        Object id = JsValues.unwrap(rawId);
        try {
            if (!(id instanceof CharSequence)) {
                throw new IllegalArgumentException("give an id, such as 'mypack:boom'; got " + JsValues.describe(id));
            }
            return action.run(id.toString());
        } catch (RuntimeException | LinkageError e) {
            report(method, e);
            return false;
        }
    }

    public String[] effects() {
        return backend.effectIds().toArray(new String[0]);
    }

    public String[] triggers() {
        return backend.triggerIds().toArray(new String[0]);
    }

    public String[] presets() {
        return backend.presetNames().toArray(new String[0]);
    }

    public boolean exists(Object id) {
        Object value = JsValues.unwrap(id);
        return value != null && backend.effectIds().contains(value.toString());
    }

    // listening

    public boolean on(Object event, Object function) {
        return listen(event, null, function);
    }

    public boolean on(Object event, Object effect, Object function) {
        return listen(event, effect, function);
    }

    private boolean listen(Object rawEvent, Object rawEffect, Object function) {
        Object event = JsValues.unwrap(rawEvent), effect = JsValues.unwrap(rawEffect);
        String call = "on('" + event + "')";
        try {
            String name = String.valueOf(event);
            if (!name.equals("start") && !name.equals("end")) {
                throw new IllegalArgumentException("there is no event called '" + event + "'; the events are 'start' and 'end'");
            }
            if (effect != null && !(effect instanceof CharSequence)) {
                throw new IllegalArgumentException("the second thing is the id of the effect to listen for; got " + JsValues.describe(effect));
            }
            Consumer<Object> callback = callback(function);
            String only = effect == null ? null : effect.toString();
            String where = location();
            backend.listen(owner, name.equals("start"), heard -> {
                if (only != null && !only.equals(heard.getEffect())) {
                    return;
                }
                try {
                    callback.accept(heard);
                } catch (RuntimeException | LinkageError e) {
                    report(call, "the function failed: " + message(e), where);
                }
            });
            return true;
        } catch (RuntimeException | LinkageError e) {
            report(call, e);
            return false;
        }
    }

    /** A script function as a Consumer, through the engine's own conversion. */
    @SuppressWarnings("unchecked")
    private Consumer<Object> callback(Object function) {
        if (function instanceof Consumer<?> java) {
            // a script engine that hands over Java functions, such as ZenScript
            return (Consumer<Object>) java;
        }
        if (!JsValues.isFunction(function)) {
            throw new IllegalArgumentException("the last thing is the function to call, such as event => { ... }; got " + JsValues.describe(function));
        }
        if (engine != null) {
            return engine.callback(function);
        }
        try {
            Class<?> context = Class.forName("org.mozilla.javascript.Context", false, loader);
            return (Consumer<Object>) context.getMethod("jsToJava", Object.class, Class.class).invoke(null, function, Consumer.class);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the script engine would not take the function: " + e, e);
        }
    }

    // players' views

    public boolean clouds(Object style) {
        return view(null, style, true);
    }

    public boolean clouds(Object who, Object style) {
        return view(who, style, false);
    }

    private boolean view(Object rawWho, Object rawStyle, boolean everyone) {
        Object style = JsValues.unwrap(rawStyle);
        try {
            if (!(style instanceof CharSequence)) {
                throw new IllegalArgumentException("give a style: 'fluffy', 'overcast', 'storm', 'sunset', 'swirl' or 'off'; got " + JsValues.describe(style));
            }
            Object who = everyone ? null : who(rawWho);
            backend.clouds("all".equals(who) ? null : who, style.toString());
            return true;
        } catch (RuntimeException | LinkageError e) {
            report("clouds", e);
            return false;
        }
    }

    public boolean shake(Object who, Object degrees) {
        return shake(who, degrees, 12);
    }

    public boolean shake(Object who, Object degrees, Object ticks) {
        return screen("shake", who, degrees, 0, 45, ticks, 0);
    }

    public boolean recoil(Object who, Object degrees) {
        return recoil(who, degrees, 12);
    }

    public boolean recoil(Object who, Object degrees, Object ticks) {
        return screen("recoil", who, degrees, -90, 90, ticks, 0);
    }

    public boolean fov(Object who, Object degrees) {
        return fov(who, degrees, 12);
    }

    public boolean fov(Object who, Object degrees, Object ticks) {
        return screen("fov", who, degrees, -90, 90, ticks, 0);
    }

    public boolean flash(Object who, Object color) {
        return flash(who, color, 12);
    }

    public boolean flash(Object who, Object color, Object ticks) {
        return flash(who, color, ticks, 1);
    }

    public boolean flash(Object who, Object color, Object ticks, Object amount) {
        int rgb;
        try {
            rgb = rgb(color);
        } catch (RuntimeException e) {
            report("flash", e);
            return false;
        }
        return screen("flash", who, amount, 0, 1, ticks, rgb);
    }

    private boolean screen(String kind, Object who, Object rawAmount, int min, int max, Object rawTicks, int rgb) {
        Object amount = JsValues.unwrap(rawAmount), ticks = JsValues.unwrap(rawTicks);
        try {
            if (!(amount instanceof Number a) || !(a.doubleValue() >= min && a.doubleValue() <= max)) {
                throw new IllegalArgumentException((kind.equals("flash") ? "how strong" : "how many degrees") + " is a number from "
                        + min + " to " + max + "; got " + JsValues.describe(amount));
            }
            if (!(ticks instanceof Number t) || !(t.doubleValue() >= 1 && t.doubleValue() <= 1200)) {
                throw new IllegalArgumentException("how long is a number of ticks from 1 to 1200 (20 ticks are a second); got " + JsValues.describe(ticks));
            }
            backend.screen(kind, who(who), ((Number) amount).floatValue(), ((Number) ticks).intValue(), rgb);
            return true;
        } catch (RuntimeException | LinkageError e) {
            report(kind, e);
            return false;
        }
    }

    private static Object who(Object raw) {
        Object value = JsValues.unwrap(raw);
        if (value == null) {
            throw new IllegalArgumentException("who is it for? Got nothing (null or undefined); give a player, a player's name or 'all'");
        }
        return value instanceof CharSequence ? value.toString() : value;
    }

    static int rgb(Object raw) {
        Object value = JsValues.unwrap(raw);
        if (value instanceof Number n && n.doubleValue() >= 0 && n.doubleValue() <= 0xFFFFFF) {
            return n.intValue();
        }
        if (value instanceof CharSequence && value.toString().matches("#[0-9a-fA-F]{6}")) {
            return Integer.parseInt(value.toString().substring(1).toLowerCase(Locale.ROOT), 16);
        }
        throw new IllegalArgumentException("a color is written '#9b5cff' (or 0x9b5cff); got " + JsValues.describe(value));
    }

    // errors

    void report(String method, Throwable error) {
        report(method, message(error), location());
    }

    private void report(String method, String problem, String where) {
        String line = "ArcEffects." + method + ": " + problem + where;
        // the same mistake in a tick event would otherwise fill the log
        if (reported.size() >= MAX_REPORTS || !reported.add(line)) {
            return;
        }
        backend.log(line);
        errorList.accept(line);
    }

    private static String message(Throwable error) {
        if (error instanceof Problem problem) {
            String path = problem.path();
            if (path.startsWith("$")) {
                path = path.substring(1);
            }
            if (path.startsWith(".")) {
                path = path.substring(1);
            }
            return path.isEmpty() ? problem.problem() : path + ": " + problem.problem();
        }
        if (error instanceof IllegalArgumentException && error.getMessage() != null) {
            return error.getMessage();
        }
        return error.toString();
    }

    /** " (boom.js line 12)" for the script line that is running, or "" if the engine cannot say. */
    private String rhinoLocation() {
        try {
            Class<?> context = Class.forName("org.mozilla.javascript.Context", false, loader);
            Object thrown;
            // Rhino works out the file and line when it makes one of its errors; some versions return it, some throw it
            try {
                thrown = context.getMethod("reportRuntimeError", String.class).invoke(null, "");
            } catch (InvocationTargetException e) {
                thrown = e.getCause();
            }
            if (thrown != null) {
                Object file = thrown.getClass().getMethod("sourceName").invoke(thrown);
                Object line = thrown.getClass().getMethod("lineNumber").invoke(thrown);
                if (file != null && !file.toString().isEmpty()) {
                    return " (" + file + " line " + line + ")";
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // no script engine on this thread
        }
        return "";
    }
}
