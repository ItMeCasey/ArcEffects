package com.itmecasey.arceffects.script.modjs;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * One effect being set up by a script: {@code ArcEffects.play('laser').from(player).to(0, 70, 0).color('#ff0000').start()}.
 * Every method returns this, and nothing happens until {@link #start}. A wrong value does not throw: it is reported with the
 * script's file and line, and {@code start} then plays nothing.
 */
public final class PlayCall {
    private final ScriptApi api;
    private Object effect, at, from, to;
    private Double look;
    private String dimension;
    private final Map<String, Object> overrides = new LinkedHashMap<>();
    private boolean broken;

    PlayCall(ScriptApi api, Object effect) {
        this.api = api;
        Object given = JsValues.unwrap(effect);
        check("play", () -> {
            if (given instanceof CharSequence) {
                this.effect = given.toString();
            } else if (given instanceof Map<?, ?>) {
                this.effect = JsValues.plain(given);
            } else {
                throw new IllegalArgumentException("give the id of an effect such as 'mypack:boom', a preset such as 'laser', or an effect object; got "
                        + JsValues.describe(given));
            }
            return null;
        });
    }

    private PlayCall check(String method, Supplier<?> action) {
        try {
            action.get();
        } catch (RuntimeException e) {
            broken = true;
            api.report(method, e);
        }
        return this;
    }

    public PlayCall at(Object place) {
        return check("at", () -> at = required(JsValues.place(place)));
    }

    public PlayCall at(Object x, Object y, Object z) {
        return check("at", () -> at = JsValues.xyz(x, y, z));
    }

    public PlayCall from(Object place) {
        return check("from", () -> from = required(JsValues.place(place)));
    }

    public PlayCall from(Object x, Object y, Object z) {
        return check("from", () -> from = JsValues.xyz(x, y, z));
    }

    public PlayCall to(Object place) {
        return check("to", () -> to = required(JsValues.place(place)));
    }

    public PlayCall to(Object x, Object y, Object z) {
        return check("to", () -> to = JsValues.xyz(x, y, z));
    }

    public PlayCall toLook() {
        return toLook(48);
    }

    public PlayCall toLook(Object range) {
        return check("toLook", () -> {
            Object value = JsValues.unwrap(range);
            if (!(value instanceof Number n) || !(n.doubleValue() >= 1 && n.doubleValue() <= 256)) {
                throw new IllegalArgumentException("how far to look is a number of blocks from 1 to 256; got " + JsValues.describe(value));
            }
            return look = n.doubleValue();
        });
    }

    public PlayCall dimension(Object id) {
        return check("dimension", () -> {
            Object value = JsValues.unwrap(id);
            if (!(value instanceof CharSequence)) {
                throw new IllegalArgumentException("give a dimension id such as 'minecraft:the_nether'; got " + JsValues.describe(value));
            }
            return dimension = value.toString();
        });
    }

    public PlayCall color(Object color) {
        return check("color", () -> overrides.put("color", ScriptApi.rgb(color)));
    }

    public PlayCall width(Object value) {
        return number("width", value, 0, 64);
    }

    public PlayCall radius(Object value) {
        return number("radius", value, 0, 128);
    }

    public PlayCall intensity(Object value) {
        return number("intensity", value, 0, 8);
    }

    public PlayCall speed(Object value) {
        return number("speed", value, 0, 32);
    }

    public PlayCall count(Object value) {
        return number("count", value, 0, 256);
    }

    public PlayCall life(Object ticks) {
        return number("life", ticks, 0, 72_000);
    }

    public PlayCall light(Object value) {
        return number("light", value, 0, 16);
    }

    public PlayCall scale(Object value) {
        return number("scale", value, 0.01, 64);
    }

    private PlayCall number(String name, Object raw, double min, double max) {
        return check(name, () -> {
            Object value = JsValues.unwrap(raw);
            if (!(value instanceof Number n)) {
                throw new IllegalArgumentException("expected a number, got " + JsValues.describe(value));
            }
            double d = n.doubleValue();
            if (!(d >= min && d <= max)) {
                throw new IllegalArgumentException("must be between " + plain(min) + " and " + plain(max) + ", got " + plain(d));
            }
            // count and life are whole numbers; a script's arithmetic often is not
            return overrides.put(name, name.equals("count") || name.equals("life") ? (double) Math.round(d) : d);
        });
    }

    private static String plain(double d) {
        return d == Math.rint(d) && Math.abs(d) < 1e15 ? String.valueOf((long) d) : String.valueOf(d);
    }

    private static Object required(Object place) {
        if (place == null) {
            throw new IllegalArgumentException("got nothing (null or undefined); give a player, an entity or a position");
        }
        return place;
    }

    /** Plays the effect. Always returns a handle; if nothing could be played, one that is not running. */
    public ScriptHandle start() {
        if (broken) {
            return ScriptHandle.NONE;
        }
        try {
            ScriptHandle handle = api.backend().play(new PlayRequest(effect, at, from, to, look, dimension, new LinkedHashMap<>(overrides)));
            return handle == null ? ScriptHandle.NONE : handle;
        } catch (RuntimeException | LinkageError e) {
            api.report("play(" + (effect instanceof String ? "'" + effect + "'" : "{...}") + ")", e);
            return ScriptHandle.NONE;
        }
    }
}
