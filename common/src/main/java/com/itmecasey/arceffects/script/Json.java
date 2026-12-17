package com.itmecasey.arceffects.script;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A small JSON reader and writer, so the effect format needs nothing but the JDK. Objects become {@code Map<String, Object>},
 * arrays {@code List<Object>}, numbers {@code Double}, and the rest {@code String}, {@code Boolean} or null.
 */
public final class Json {
    private static final int MAX_DEPTH = 32;

    private final String text;
    private int at;

    private Json(String text) {
        this.text = text;
    }

    public static Object parse(String text) {
        Json json = new Json(text.startsWith("﻿") ? text.substring(1) : text);
        Object value = json.value(0);
        json.space();
        if (json.at < json.text.length()) {
            throw json.fail("there is more text after the end of the JSON");
        }
        return value;
    }

    private Problem fail(String what) {
        int line = 1, column = 1;
        for (int i = 0; i < at && i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                line++;
                column = 1;
            } else {
                column++;
            }
        }
        return new Problem("$", "invalid JSON at line " + line + ", column " + column + ": " + what);
    }

    private void space() {
        while (at < text.length() && " \t\r\n".indexOf(text.charAt(at)) >= 0) {
            at++;
        }
    }

    private Object value(int depth) {
        if (depth > MAX_DEPTH) {
            throw fail("nested too deeply");
        }
        space();
        if (at >= text.length()) {
            throw fail("the file ends early");
        }
        char c = text.charAt(at);
        if (c == '{') {
            at++;
            Map<String, Object> out = new LinkedHashMap<>();
            space();
            if (eat('}')) {
                return out;
            }
            do {
                space();
                if (at >= text.length() || text.charAt(at) != '"') {
                    throw fail("expected a name in double quotes (is there a comma after the last entry?)");
                }
                String key = string();
                space();
                if (!eat(':')) {
                    throw fail("expected ':' after \"" + key + "\"");
                }
                if (out.containsKey(key)) {
                    throw fail("\"" + key + "\" appears twice in the same object");
                }
                out.put(key, value(depth + 1));
                space();
            } while (eat(','));
            if (!eat('}')) {
                throw fail("expected ',' or '}'");
            }
            return out;
        }
        if (c == '[') {
            at++;
            List<Object> out = new ArrayList<>();
            space();
            if (eat(']')) {
                return out;
            }
            do {
                out.add(value(depth + 1));
                space();
            } while (eat(','));
            if (!eat(']')) {
                throw fail("expected ',' or ']'");
            }
            return out;
        }
        if (c == '"') {
            return string();
        }
        if (text.startsWith("true", at)) {
            at += 4;
            return Boolean.TRUE;
        }
        if (text.startsWith("false", at)) {
            at += 5;
            return Boolean.FALSE;
        }
        if (text.startsWith("null", at)) {
            at += 4;
            return null;
        }
        int from = at;
        while (at < text.length() && "+-.eE0123456789".indexOf(text.charAt(at)) >= 0) {
            at++;
        }
        if (at == from) {
            throw fail("unexpected character '" + c + "'");
        }
        try {
            return Double.valueOf(text.substring(from, at));
        } catch (NumberFormatException e) {
            at = from;
            throw fail("that is not a number");
        }
    }

    private boolean eat(char c) {
        if (at < text.length() && text.charAt(at) == c) {
            at++;
            return true;
        }
        return false;
    }

    private String string() {
        at++;
        StringBuilder out = new StringBuilder();
        while (at < text.length()) {
            char c = text.charAt(at++);
            if (c == '"') {
                return out.toString();
            }
            if (c == '\n') {
                break;
            }
            if (c != '\\') {
                out.append(c);
                continue;
            }
            if (at >= text.length()) {
                break;
            }
            char e = text.charAt(at++);
            switch (e) {
                case 'n' -> out.append('\n');
                case 't' -> out.append('\t');
                case 'r' -> out.append('\r');
                case 'b' -> out.append('\b');
                case 'f' -> out.append('\f');
                case 'u' -> {
                    if (at + 4 > text.length()) {
                        throw fail("a \\u escape needs four digits");
                    }
                    try {
                        out.append((char) Integer.parseInt(text.substring(at, at + 4), 16));
                    } catch (NumberFormatException x) {
                        throw fail("a \\u escape needs four hex digits");
                    }
                    at += 4;
                }
                default -> out.append(e);
            }
        }
        throw fail("a string is missing its closing quote");
    }

    /** Writes a tree of maps, lists, strings, numbers and booleans as JSON. */
    public static String write(Object value) {
        StringBuilder out = new StringBuilder();
        write(out, value, 0);
        return out.toString();
    }

    private static void write(StringBuilder out, Object value, int depth) {
        if (depth > MAX_DEPTH) {
            throw new Problem("$", "nested too deeply");
        }
        if (value == null) {
            out.append("null");
        } else if (value instanceof Map<?, ?> map) {
            out.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                quote(out, String.valueOf(entry.getKey()));
                out.append(':');
                write(out, entry.getValue(), depth + 1);
            }
            out.append('}');
        } else if (value instanceof Iterable<?> list) {
            out.append('[');
            boolean first = true;
            for (Object item : list) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                write(out, item, depth + 1);
            }
            out.append(']');
        } else if (value instanceof Number || value instanceof Boolean) {
            out.append(value);
        } else {
            quote(out, String.valueOf(value));
        }
    }

    private static void quote(StringBuilder out, String s) {
        out.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c < 0x20) {
                out.append(String.format("\\u%04x", (int) c));
            } else {
                out.append(c);
            }
        }
        out.append('"');
    }
}
