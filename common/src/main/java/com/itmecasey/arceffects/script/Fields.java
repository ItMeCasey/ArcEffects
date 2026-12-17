package com.itmecasey.arceffects.script;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Typed, checked reads from one JSON object. Every complaint names the path of the value it is about. */
final class Fields {
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");

    final String path;
    private final Map<?, ?> map;

    Fields(String path, Object value) {
        this.path = path;
        if (!(value instanceof Map<?, ?> m)) {
            throw new Problem(path, "expected an object in { }");
        }
        this.map = m;
    }

    Problem bad(String key, String what) {
        return new Problem(path + "." + key, what);
    }

    static List<String> sorted(Set<String> values) {
        return values.stream().sorted().collect(Collectors.toList());
    }

    void only(Set<String> allowed) {
        for (Object key : map.keySet()) {
            if (!allowed.contains(String.valueOf(key))) {
                throw bad(String.valueOf(key), "unknown field; this object can have " + sorted(allowed));
            }
        }
    }

    boolean has(String key) {
        return map.get(key) != null;
    }

    Object raw(String key) {
        return map.get(key);
    }

    double number(String key, double fallback, double min, double max) {
        Object value = map.get(key);
        if (value == null) {
            return fallback;
        }
        if (!(value instanceof Number n)) {
            throw bad(key, "expected a number");
        }
        double d = n.doubleValue();
        if (!(d >= min && d <= max)) {
            throw bad(key, "must be between " + plain(min) + " and " + plain(max) + ", got " + plain(d));
        }
        return d;
    }

    int whole(String key, int fallback, int min, int max) {
        double d = number(key, fallback, min, max);
        if (d != Math.rint(d)) {
            throw bad(key, "expected a whole number");
        }
        return (int) d;
    }

    boolean flag(String key, boolean fallback) {
        Object value = map.get(key);
        if (value == null) {
            return fallback;
        }
        if (!(value instanceof Boolean b)) {
            throw bad(key, "expected true or false");
        }
        return b;
    }

    String text(String key, String fallback) {
        Object value = map.get(key);
        if (value == null) {
            return fallback;
        }
        if (!(value instanceof String s)) {
            throw bad(key, "expected text in double quotes");
        }
        return s;
    }

    String choice(String key, String fallback, Set<String> choices) {
        String value = text(key, fallback);
        if (value != null && !choices.contains(value)) {
            throw bad(key, "\"" + value + "\" is not one of " + sorted(choices));
        }
        return value;
    }

    String id(String key, String fallback) {
        String value = text(key, fallback);
        if (value != null && !ID.matcher(value).matches()) {
            throw bad(key, "\"" + value + "\" is not an id; ids look like namespace:name, in lower case");
        }
        return value;
    }

    /** An id, or a tag written as #namespace:name. */
    String idOrTag(String key) {
        String value = text(key, null);
        if (value != null && !ID.matcher(value.startsWith("#") ? value.substring(1) : value).matches()) {
            throw bad(key, "\"" + value + "\" is not an id or a tag; write namespace:name or #namespace:name, in lower case");
        }
        return value;
    }

    int color(String key, int fallback) {
        Object value = map.get(key);
        if (value == null) {
            return fallback;
        }
        if (!(value instanceof String s) || !COLOR.matcher(s).matches()) {
            throw bad(key, "expected a color like \"#9b5cff\"");
        }
        return Integer.parseInt(s.substring(1), 16);
    }

    double[] triple(String key, double max) {
        Object value = map.get(key);
        if (value == null) {
            return null;
        }
        if (!(value instanceof List<?> list) || list.size() != 3) {
            throw bad(key, "expected three numbers, like [0, 1.5, 0]");
        }
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) {
            if (!(list.get(i) instanceof Number n) || !(Math.abs(n.doubleValue()) <= max)) {
                throw new Problem(path + "." + key + "[" + i + "]", "expected a number between -" + plain(max) + " and " + plain(max));
            }
            out[i] = ((Number) list.get(i)).doubleValue();
        }
        return out;
    }

    static String plain(double d) {
        return d == Math.rint(d) && Math.abs(d) < 1e15 ? String.valueOf((long) d) : String.valueOf(d);
    }
}
