package com.itmecasey.arceffects.script;

import java.util.Locale;
import java.util.Set;

/**
 * Where a layer is, relative to the play: {@code origin} is where the effect was played, {@code self} the entity that caused
 * it, {@code hand} that entity's main hand, and {@code target} the entity it was aimed at. {@code self}, {@code hand} and
 * {@code target} fall back to the origin when there is no such entity.
 *
 * @param x the offset in blocks: east, or for a hand right
 * @param y up
 * @param z south, or for a hand forward
 */
public record Pos(Base base, double x, double y, double z) {
    public enum Base { ORIGIN, SELF, HAND, TARGET }

    public static final Pos ORIGIN = new Pos(Base.ORIGIN, 0, 0, 0), SELF = new Pos(Base.SELF, 0, 0, 0),
            HAND = new Pos(Base.HAND, 0, 0, 0), TARGET = new Pos(Base.TARGET, 0, 0, 0);
    private static final Set<String> BASES = Set.of("origin", "self", "hand", "target");

    static Pos read(Fields fields, String key, Pos fallback) {
        Object value = fields.raw(key);
        if (value == null) {
            return fallback;
        }
        if (value instanceof String) {
            return new Pos(base(fields.choice(key, null, BASES)), 0, 0, 0);
        }
        Fields o = new Fields(fields.path + "." + key, value);
        o.only(Set.of("at", "offset"));
        double[] off = o.triple("offset", 256);
        if (off == null) {
            off = new double[3];
        }
        return new Pos(base(o.choice("at", "origin", BASES)), off[0], off[1], off[2]);
    }

    private static Base base(String name) {
        return Base.valueOf(name.toUpperCase(Locale.ROOT));
    }
}
