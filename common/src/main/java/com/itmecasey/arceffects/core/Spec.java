package com.itmecasey.arceffects.core;

/**
 * What to draw, without where. A beam uses {@code path}, {@code style} and {@code mods}; every other effect is picked by
 * {@code effect} alone. {@code life} is in ticks, and 0 or less lasts until it is stopped.
 *
 * @param width multiplies every stroke width
 * @param radius size in blocks of area effects
 * @param intensity multiplies brightness
 * @param speed multiplies animation speed
 * @param count strands, arms, orbs or bolts; 0 picks the effect's own default
 */
public record Spec(String effect, String path, String style, int mods, int color, float width, float radius,
                   float intensity, float speed, int count, int life, float light, String sound, Tune tune) {
    public Spec(String effect, String path, String style, int mods, int color, float width, float radius,
                float intensity, float speed, int count, int life) {
        this(effect, path, style, mods, color, width, radius, intensity, speed, count, life, 0, effect.equals("beam") ? style : effect, Tune.NONE);
    }

    public static final int END_GLOW = 1, SOURCE_GLOW = 2, SPARKS = 4, FLICKER = 8, PULSE = 16, ORBS = 32, DRAW_ON = 64;

    public static Spec beam(String path, String style, int color) {
        return new Spec("beam", path, style, END_GLOW | SOURCE_GLOW, color, 1, 1, 1, 1, 0, 20);
    }

    public static Spec of(String effect, int color) {
        return new Spec(effect, "", "", 0, color, 1, 1, 1, 1, 0, 20);
    }

    public boolean has(int mod) {
        return (mods & mod) != 0;
    }

    public Spec with(int mod) {
        return new Spec(effect, path, style, mods | mod, color, width, radius, intensity, speed, count, life, light, sound, tune);
    }

    public Spec without(int mod) {
        return new Spec(effect, path, style, mods & ~mod, color, width, radius, intensity, speed, count, life, light, sound, tune);
    }

    public Spec color(int v) {
        return new Spec(effect, path, style, mods, v, width, radius, intensity, speed, count, life, light, sound, tune);
    }

    public Spec width(float v) {
        return new Spec(effect, path, style, mods, color, v, radius, intensity, speed, count, life, light, sound, tune);
    }

    public Spec radius(float v) {
        return new Spec(effect, path, style, mods, color, width, v, intensity, speed, count, life, light, sound, tune);
    }

    public Spec intensity(float v) {
        return new Spec(effect, path, style, mods, color, width, radius, v, speed, count, life, light, sound, tune);
    }

    public Spec speed(float v) {
        return new Spec(effect, path, style, mods, color, width, radius, intensity, v, count, life, light, sound, tune);
    }

    public Spec count(int v) {
        return new Spec(effect, path, style, mods, color, width, radius, intensity, speed, v, life, light, sound, tune);
    }

    /** How far the effect lights up the blocks around it, in blocks. 0 is off. */
    public Spec light(float v) {
        return new Spec(effect, path, style, mods, color, width, radius, intensity, speed, count, life, v, sound, tune);
    }

    /** Which sound plays with the effect, by name; empty for none. */
    public Spec sound(String v) {
        return new Spec(effect, path, style, mods, color, width, radius, intensity, speed, count, life, light, v, tune);
    }

    /** Layer colors, taper and strength. */
    public Spec tune(Tune v) {
        return new Spec(effect, path, style, mods, color, width, radius, intensity, speed, count, life, light, sound, v);
    }

    public Spec life(int v) {
        return new Spec(effect, path, style, mods, color, width, radius, intensity, speed, count, v, light, sound, tune);
    }
}
