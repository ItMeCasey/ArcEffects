package com.itmecasey.arceffects.script.modjs;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns what a script passes into plain Java. Rhino's objects are Maps and its arrays Lists, so this needs no script engine on
 * the classpath; the few Rhino types without a JDK interface are recognized by name.
 */
final class JsValues {
    /** KubeJS comes with its own fork of Rhino. */
    private static final String KUBEJS_RHINO = "dev.latvian.mods.rhino.";

    private JsValues() {
    }

    /** Maps, lists, strings, numbers, booleans and null, all the way down. */
    static Object plain(Object value) {
        return plain(value, "", 0);
    }

    private static Object plain(Object value, String path, int depth) {
        value = unwrap(value);
        if (depth > 32) {
            throw new IllegalArgumentException(where(path) + "is nested too deeply (does the object contain itself?)");
        }
        if (value == null || value instanceof Number || value instanceof Boolean) {
            return value;
        }
        if (value instanceof CharSequence) {
            return value.toString();
        }
        if (isFunction(value)) {
            throw new IllegalArgumentException(where(path) + "is a function, and a value belongs there");
        }
        if (value instanceof List<?> list) {
            List<Object> out = new ArrayList<>();
            for (int i = 0; i < list.size(); i++) {
                out.add(plain(list.get(i), path + "[" + i + "]", depth + 1));
            }
            return out;
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = String.valueOf(entry.getKey());
                Object item = plain(entry.getValue(), path.isEmpty() ? key : path + "." + key, depth + 1);
                // { color: undefined } means the same as leaving color out
                if (item != null) {
                    out.put(key, item);
                }
            }
            return out;
        }
        throw new IllegalArgumentException(where(path) + "has to be text, a number, true or false, a list or an object, and got " + describe(value));
    }

    private static String where(String path) {
        return path.isEmpty() ? "this " : path + " ";
    }

    /** {@code null} for undefined, the Java object for a wrapped Java object, anything else as it is. */
    static Object unwrap(Object value) {
        if (value == null) {
            return null;
        }
        String name = value.getClass().getName();
        String engine = name.startsWith(KUBEJS_RHINO) ? KUBEJS_RHINO : "org.mozilla.javascript.";
        if (name.equals(engine + "Undefined") || name.equals(engine + "UniqueTag") || name.startsWith(engine + "Undefined$")) {
            return null;
        }
        if (name.startsWith(engine) || name.startsWith("com.itmecasey.modjs.script.names.")) {
            for (Class<?> type = value.getClass(); type != null; type = type.getSuperclass()) {
                for (Class<?> face : type.getInterfaces()) {
                    if (face.getName().equals(engine + "Wrapper")) {
                        try {
                            return face.getMethod("unwrap").invoke(value);
                        } catch (ReflectiveOperationException e) {
                            return value;
                        }
                    }
                }
            }
        }
        return value;
    }

    static boolean isFunction(Object value) {
        for (Class<?> type = value == null ? null : value.getClass(); type != null; type = type.getSuperclass()) {
            if (type.getName().equals("org.mozilla.javascript.BaseFunction") || type.getName().equals(KUBEJS_RHINO + "BaseFunction")) {
                return true;
            }
        }
        return false;
    }

    /** What a place argument is: {x, y, z} and [x, y, z] become a double[3], everything else is left for the backend. */
    static Object place(Object value) {
        value = unwrap(value);
        if (value instanceof CharSequence) {
            return value.toString();
        }
        if (value instanceof List<?> list && (list.isEmpty() || unwrap(list.get(0)) instanceof Number)) {
            if (list.size() != 3) {
                throw new IllegalArgumentException("a position as a list needs three numbers, like [0, 64, 0]; this one has " + list.size());
            }
            return xyz(list.get(0), list.get(1), list.get(2));
        }
        if (value instanceof Map<?, ?> map) {
            if (map.containsKey("x") && map.containsKey("y") && map.containsKey("z")) {
                return xyz(map.get("x"), map.get("y"), map.get("z"));
            }
            throw new IllegalArgumentException("a position as an object needs x, y and z, like {x: 0, y: 64, z: 0}; this one has " + map.keySet());
        }
        return value;
    }

    static double[] xyz(Object x, Object y, Object z) {
        return new double[] {coordinate("x", x), coordinate("y", y), coordinate("z", z)};
    }

    private static double coordinate(String axis, Object value) {
        value = unwrap(value);
        if (value instanceof Number n && Double.isFinite(n.doubleValue())) {
            return n.doubleValue();
        }
        throw new IllegalArgumentException(axis + " has to be a number, and got " + describe(value));
    }

    static String describe(Object value) {
        value = unwrap(value);
        if (value == null) {
            return "nothing (null or undefined)";
        }
        if (value instanceof CharSequence) {
            return "the text '" + value + "'";
        }
        if (value instanceof Number || value instanceof Boolean) {
            return String.valueOf(value);
        }
        if (value instanceof List<?>) {
            return "a list";
        }
        if (value instanceof Map<?, ?>) {
            return "an object";
        }
        if (isFunction(value)) {
            return "a function";
        }
        return "a " + value.getClass().getSimpleName();
    }
}
