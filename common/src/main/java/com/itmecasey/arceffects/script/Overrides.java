package com.itmecasey.arceffects.script;

import com.itmecasey.arceffects.core.Spec;
import java.util.Map;
import java.util.Set;

/**
 * Changes made to every visual layer of an effect for one play. Anything left out stays as the effect was written.
 * {@code scale} multiplies width and radius together.
 */
public final class Overrides {
    public static final Overrides NONE = new Overrides(Map.of());

    private final Integer color, count, life;
    private final Float width, radius, intensity, speed, light;
    private final float scale;

    private Overrides(Map<String, ?> values) {
        Fields f = new Fields("$", values);
        f.only(Set.of("color", "width", "radius", "intensity", "speed", "count", "life", "light", "scale"));
        Object c = f.raw("color");
        // scripts often have the color as a number already
        color = c == null ? null : c instanceof Number n ? Integer.valueOf(n.intValue() & 0xFFFFFF) : Integer.valueOf(f.color("color", 0));
        count = f.has("count") ? Integer.valueOf(f.whole("count", 0, 0, 256)) : null;
        life = f.has("life") ? Integer.valueOf(f.whole("life", 0, 0, Layer.MAX_LIFE)) : null;
        width = f.has("width") ? Float.valueOf((float) f.number("width", 1, 0, 64)) : null;
        radius = f.has("radius") ? Float.valueOf((float) f.number("radius", 1, 0, 128)) : null;
        intensity = f.has("intensity") ? Float.valueOf((float) f.number("intensity", 1, 0, 8)) : null;
        speed = f.has("speed") ? Float.valueOf((float) f.number("speed", 1, 0, 32)) : null;
        light = f.has("light") ? Float.valueOf((float) f.number("light", 0, 0, 16)) : null;
        scale = (float) f.number("scale", 1, 0.01, 64);
    }

    /** From names and values, the same names a layer uses. Throws {@link Problem} if one is wrong. */
    public static Overrides of(Map<String, ?> values) {
        return values == null || values.isEmpty() ? NONE : new Overrides(values);
    }

    public Spec apply(Spec spec) {
        if (this == NONE) {
            return spec;
        }
        if (color != null) {
            spec = spec.color(color);
        }
        if (width != null) {
            spec = spec.width(width);
        }
        if (radius != null) {
            spec = spec.radius(radius);
        }
        if (intensity != null) {
            spec = spec.intensity(intensity);
        }
        if (speed != null) {
            spec = spec.speed(speed);
        }
        if (count != null) {
            spec = spec.count(count);
        }
        if (life != null) {
            spec = spec.life(life);
        }
        if (light != null) {
            spec = spec.light(light);
        }
        if (scale != 1) {
            spec = spec.width(Math.min(64, spec.width() * scale)).radius(Math.min(128, spec.radius() * scale));
        }
        return spec;
    }
}
