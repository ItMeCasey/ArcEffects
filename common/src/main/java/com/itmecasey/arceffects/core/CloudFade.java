package com.itmecasey.arceffects.core;

/**
 * Eases generated clouds in, out, and from one style to another over about as long as vanilla's rain takes. There is only
 * ever one sky: what changes is the style it is made with, plus an opacity for coming and going.
 */
public final class CloudFade {
    /** How long a whole fade takes. Vanilla's rain level moves 0.01 a tick. */
    public static final double SECONDS = 5;

    private Clouds.Style target, from, to, current;
    private double amount, mix = 1;
    private int generation;

    // what keeps the pattern in place while speed, swirl and size change under it
    private Clouds.Style followed;
    private double driftOffset, timeOffset, shiftX, shiftZ;

    /** Heads for this style, or for no clouds if null, from wherever things are now. */
    public void set(Clouds.Style value) {
        target = value;
        if (value == null) {
            return;
        }
        if (current == null) {
            // nothing is showing, so there is nothing to blend from: only the opacity moves
            place(value);
            amount = 0;
        } else if (!value.equals(to)) {
            from = current;
            to = value;
            mix = 0;
        }
    }

    /** Shows this style, or nothing if null, at once. */
    public void snap(Clouds.Style value) {
        target = value;
        place(value);
        amount = value == null ? 0 : 1;
    }

    private void place(Clouds.Style value) {
        current = from = to = value;
        mix = 1;
        generation++;
        followed = null;
        driftOffset = timeOffset = shiftX = shiftZ = 0;
    }

    public boolean fading() {
        return current != null && (mix < 1 || amount != (target == null ? 0 : 1));
    }

    public void advance(double seconds) {
        if (!fading() || !(seconds > 0)) {
            return;
        }
        double step = seconds / SECONDS;
        amount = target == null ? Math.max(0, amount - step) : Math.min(1, amount + step);
        if (mix < 1) {
            mix = Math.min(1, mix + step);
            current = mix >= 1 ? to : lerp(from, to, mix);
        }
        if (target == null && amount <= 0) {
            current = from = to = null;
            mix = 1;
        }
    }

    /** What was asked for, or null for off. */
    public Clouds.Style target() {
        return target;
    }

    /** What to draw right now, or null with nothing to draw. */
    public Clouds.Style current() {
        return current;
    }

    /** How much of the generated sky is there, 0 to 1. Vanilla's clouds get the rest. */
    public double amount() {
        return current == null ? 0 : amount;
    }

    /** Goes up when the sky has to be made from scratch, not eased into. */
    public int generation() {
        return generation;
    }

    /**
     * Call once a frame before reading {@link #drift}, {@link #time} or the shifts. The noise is laid out by time times
     * speed, time times swirl and position over size, so changing any of those alone would throw the pattern somewhere else.
     */
    public void follow(double ticks, double cameraX, double cameraZ) {
        Clouds.Style s = current, was = followed;
        if (s == null || s == was) {
            return;
        }
        if (was != null) {
            driftOffset += ticks / 20 * (was.speed() - s.speed());
            if (was.swirl() != s.swirl()) {
                double phase = wrap(ticks + timeOffset);
                timeOffset += phase * (Math.max(0.01, was.swirl()) / Math.max(0.01, s.swirl()) - 1);
            }
            if (was.size() != s.size() && was.size() > 0) {
                double grow = s.size() / was.size() - 1;
                shiftX += (cameraX + shiftX - drift(ticks)) * grow;
                shiftZ += (cameraZ + shiftZ) * grow;
            }
        }
        followed = s;
    }

    /** How far the clouds have blown, in blocks. */
    public double drift(double ticks) {
        return current == null ? 0 : ticks / 20 * current.speed() + driftOffset;
    }

    /** The clock the churn runs on, in ticks. */
    public double time(double ticks) {
        return wrap(ticks + timeOffset);
    }

    public double shiftX() {
        return shiftX;
    }

    public double shiftZ() {
        return shiftZ;
    }

    private static double wrap(double ticks) {
        double w = ticks % 200000;
        return w < 0 ? w + 200000 : w;
    }

    static Clouds.Style lerp(Clouds.Style a, Clouds.Style b, double t) {
        return new Clouds.Style(mix(a.height(), b.height(), t), mix(a.coverage(), b.coverage(), t), mix(a.size(), b.size(), t),
                Colors.mix(a.color(), b.color(), t), Colors.mix(a.rainColor(), b.rainColor(), t), Colors.mix(a.stormColor(), b.stormColor(), t),
                mix(a.speed(), b.speed(), t), mix(a.swirl(), b.swirl(), t), mix(a.flicker(), b.flicker(), t));
    }

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
