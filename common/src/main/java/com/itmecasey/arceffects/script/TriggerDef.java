package com.itmecasey.arceffects.script;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** A checked trigger definition: one {@code arceffects/triggers/<name>.json}. */
public final class TriggerDef {
    public enum On {
        ITEM_USE, HIT_ENTITY, KILL, BLOCK_PLACE, BLOCK_BREAK, BLOCK_CLICK, PROJECTILE_IMPACT, ENTER_AREA, WEATHER_CHANGE, BLOCK_AMBIENT
    }

    public enum At { SELF, LOOK, TARGET, BLOCK }

    public final On on;
    public final String play;
    public final At at;
    /** Added to the place the effect is played; null for nothing. */
    public final double[] offset;
    public final double range, chance;
    public final int cooldown;
    public final Overrides overrides;
    // conditions; null means anything matches
    public final String item, itemName, block, entity, dimension, weather, button;
    public final Boolean sneaking;
    /** enter_area: min x, y, z then max x, y, z. */
    public final double[] area;
    /** block_ambient: how many blocks may play at once, and the ticks between replays of an effect that ends. */
    public final int max, every;

    private TriggerDef(Fields f) {
        String kind = f.choice("on", null, names(On.values()));
        if (kind == null) {
            throw f.bad("on", "a trigger needs \"on\", one of " + Fields.sorted(names(On.values())));
        }
        on = On.valueOf(kind.toUpperCase(Locale.ROOT));
        boolean ambient = on == On.BLOCK_AMBIENT;
        f.only(ambient ? Set.of("on", "match", "play", "offset", "range", "max", "every", "with")
                : on == On.ENTER_AREA ? Set.of("on", "match", "play", "at", "offset", "area", "cooldown", "chance", "with", "range")
                : Set.of("on", "match", "play", "at", "offset", "cooldown", "chance", "with", "range"));
        play = f.id("play", null);
        if (play == null) {
            throw f.bad("play", "a trigger needs \"play\", the id of the effect it plays");
        }
        String where = f.choice("at", defaultAt(on).name().toLowerCase(Locale.ROOT), names(At.values()));
        at = At.valueOf(where.toUpperCase(Locale.ROOT));
        offset = f.triple("offset", 256);
        range = f.number("range", ambient ? 16 : 48, 1, ambient ? 32 : 256);
        chance = f.number("chance", 1, 0, 1);
        cooldown = f.whole("cooldown", 0, 0, 1_728_000);
        max = f.whole("max", 16, 1, 128);
        every = f.whole("every", 0, 0, Layer.MAX_AT);
        Overrides with = Overrides.NONE;
        if (f.has("with")) {
            new Fields("$.with", f.raw("with"));
            @SuppressWarnings("unchecked")
            Map<String, ?> values = (Map<String, ?>) f.raw("with");
            try {
                with = Overrides.of(values);
            } catch (Problem p) {
                throw new Problem("$.with" + p.path().substring(1), p.problem());
            }
        }
        overrides = with;
        Fields m = new Fields("$.match", f.has("match") ? f.raw("match") : Map.of());
        m.only(matchable(on));
        item = m.idOrTag("item");
        itemName = m.text("item_name", null);
        block = m.idOrTag("block");
        entity = m.idOrTag("entity");
        dimension = m.id("dimension", null);
        weather = m.choice("weather", null, Set.of("clear", "rain", "thunder"));
        button = m.choice("button", on == On.BLOCK_CLICK ? "right" : null, Set.of("right", "left"));
        sneaking = m.has("sneaking") ? Boolean.valueOf(m.flag("sneaking", false)) : null;
        if (ambient && block == null) {
            throw new Problem("$.match.block", "a block_ambient trigger needs the block or #tag it belongs to");
        }
        area = on == On.ENTER_AREA ? area(f) : null;
    }

    private static double[] area(Fields f) {
        if (!f.has("area")) {
            throw f.bad("area", "an enter_area trigger needs an \"area\" with \"min\" and \"max\", or \"center\" and \"radius\"");
        }
        Fields a = new Fields("$.area", f.raw("area"));
        a.only(Set.of("min", "max", "center", "radius"));
        double[] min = a.triple("min", 3.0e7), max = a.triple("max", 3.0e7), center = a.triple("center", 3.0e7);
        if (min != null && max != null && center == null && !a.has("radius")) {
            // the corners are block positions, both included
            return new double[] {Math.min(min[0], max[0]), Math.min(min[1], max[1]), Math.min(min[2], max[2]),
                    Math.max(min[0], max[0]) + 1, Math.max(min[1], max[1]) + 1, Math.max(min[2], max[2]) + 1};
        }
        if (center != null && a.has("radius") && min == null && max == null) {
            double r = a.number("radius", 1, 0.5, 10_000);
            return new double[] {center[0] - r, center[1] - r, center[2] - r, center[0] + r, center[1] + r, center[2] + r};
        }
        throw new Problem("$.area", "write either \"min\" and \"max\", or \"center\" and \"radius\"");
    }

    private static At defaultAt(On on) {
        return switch (on) {
            case ITEM_USE -> At.LOOK;
            case HIT_ENTITY, KILL -> At.TARGET;
            case BLOCK_PLACE, BLOCK_BREAK, BLOCK_CLICK, PROJECTILE_IMPACT, BLOCK_AMBIENT -> At.BLOCK;
            case ENTER_AREA, WEATHER_CHANGE -> At.SELF;
        };
    }

    private static Set<String> matchable(On on) {
        return switch (on) {
            case ITEM_USE, ENTER_AREA -> Set.of("item", "item_name", "sneaking", "dimension");
            case HIT_ENTITY, KILL -> Set.of("item", "item_name", "entity", "sneaking", "dimension");
            case BLOCK_PLACE, BLOCK_BREAK -> Set.of("item", "item_name", "block", "sneaking", "dimension");
            case BLOCK_CLICK -> Set.of("item", "item_name", "block", "button", "sneaking", "dimension");
            case PROJECTILE_IMPACT -> Set.of("entity", "block", "dimension");
            case WEATHER_CHANGE -> Set.of("weather", "dimension");
            case BLOCK_AMBIENT -> Set.of("block", "dimension");
        };
    }

    private static Set<String> names(Enum<?>[] values) {
        Set<String> out = new HashSet<>();
        for (Enum<?> value : values) {
            out.add(value.name().toLowerCase(Locale.ROOT));
        }
        return out;
    }

    public static TriggerDef parse(String json) {
        return of(Json.parse(json));
    }

    /** From a tree of maps and lists, as {@link Json#parse} returns or a script hands over. Throws {@link Problem}. */
    public static TriggerDef of(Object tree) {
        return new TriggerDef(new Fields("$", tree));
    }
}
