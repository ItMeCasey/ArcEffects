package com.itmecasey.arceffects.script.crafttweaker;

import com.blamejared.crafttweaker.api.CraftTweakerAPI;
import com.blamejared.crafttweaker.api.data.IData;
import com.itmecasey.arceffects.script.Json;
import com.itmecasey.arceffects.script.Problem;
import com.itmecasey.arceffects.script.modjs.Backend;
import com.itmecasey.arceffects.script.modjs.ScriptApi;
import com.itmecasey.arceffects.server.script.ScriptBackend;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Connects the ZenScript classes of this package to the same {@link ScriptApi} that ModJS scripts get, so names, messages and
 * behavior stay the same. Everything a CraftTweaker script loader defines belongs to the owner {@code crafttweaker:<loader>},
 * which is cleared when that loader runs its scripts again.
 */
final class ZenBridge {
    private static volatile ScriptApi api;

    private ZenBridge() {
    }

    static void begin(String loader) {
        String owner = "crafttweaker:" + loader;
        Backend backend = backend();
        backend.clear(owner);
        api = make(backend, owner);
    }

    static ScriptApi api() {
        ScriptApi current = api;
        if (current == null) {
            api = current = make(backend(), "crafttweaker:crafttweaker");
        }
        return current;
    }

    private static ScriptApi make(Backend backend, String owner) {
        // errors go to the game's log through the backend, and to crafttweaker.log, where pack makers look
        return new ScriptApi(backend, owner, line -> CraftTweakerAPI.getLogger("ArcEffects").error(line), ZenBridge.class.getClassLoader())
                .locatedBy(ZenBridge::location);
    }

    private static Backend backend() {
        Backend game = new ScriptBackend();
        return (Backend) Proxy.newProxyInstance(ZenBridge.class.getClassLoader(), new Class<?>[] {Backend.class}, (proxy, method, args) -> {
            if (method.getName().equals("log")) {
                game.log(String.valueOf(args[0]).replace(", such as ItemEvents.rightClicked", ", such as the function of ArcEffects.on"));
                return null;
            }
            try {
                return method.invoke(game, args);
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof IllegalArgumentException wrong && !(cause instanceof Problem) && wrong.getMessage() != null) {
                    throw new IllegalArgumentException(wrong.getMessage().replace(", such as ItemEvents.rightClicked", ", such as the function of ArcEffects.on"));
                }
                throw cause;
            }
        });
    }

    /** " (effects.zs line 12)" for the script line that is running, or "". Scripts are compiled with their file and line numbers. */
    private static String location() {
        Optional<StackWalker.StackFrame> frame = StackWalker.getInstance().walk(frames -> frames
                .filter(f -> f.getFileName() != null && f.getFileName().endsWith(".zs")).findFirst());
        return frame.map(f -> " (" + f.getFileName() + (f.getLineNumber() > 0 ? " line " + f.getLineNumber() : "") + ")").orElse("");
    }

    /** A ZenScript map, list or value as plain Java, shaped like the JSON. */
    static Object plain(IData data) {
        if (data == null) {
            return null;
        }
        switch (data.getType()) {
            case MAP: {
                Map<String, Object> out = new LinkedHashMap<>();
                for (String key : data.getKeys()) {
                    out.put(key, plain(data.getAt(key)));
                }
                return out;
            }
            case LIST:
            case BYTE_ARRAY:
            case INT_ARRAY:
            case LONG_ARRAY: {
                List<Object> out = new ArrayList<>();
                for (IData item : data.asList()) {
                    out.add(plain(item));
                }
                return out;
            }
            case BOOL:
                return data.asBool();
            case STRING:
                return data.getAsString();
            case BYTE:
                // CraftTweaker keeps data as NBT, where true and false inside a list are bytes; numbers in a script are never bytes
                return data.asLong() == 0 ? (Object) Boolean.FALSE : data.asLong() == 1 ? (Object) Boolean.TRUE : (Object) (double) data.asLong();
            case SHORT:
            case INT:
            case LONG:
                return (double) data.asLong();
            case FLOAT:
                // through text, so 0.7 stays 0.7
                return Double.parseDouble(Float.toString(data.asFloat()));
            case DOUBLE:
                return data.asDouble();
            default:
                return null;
        }
    }

    /** JSON text as plain Java. Text that is not JSON is handed on as it is, so the API's own message names what belongs there. */
    static Object json(String call, String text) {
        try {
            return Json.parse(text);
        } catch (RuntimeException e) {
            api().reportProblem(call, e);
            return INVALID;
        }
    }

    static final Object INVALID = new Object();
}
