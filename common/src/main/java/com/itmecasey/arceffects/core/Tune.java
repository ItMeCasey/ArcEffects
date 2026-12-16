package com.itmecasey.arceffects.core;

/**
 * The finer controls of a beam. Colors are 0xRRGGBB, or -1 to let the effect derive them from its main color.
 *
 * @param halo the soft outer layer
 * @param body the main layer
 * @param core the hot center
 * @param second the thinner second strand of a stream
 * @param arc the glow of lightning arcs
 * @param arcCore the hot line inside lightning arcs
 * @param spread how much wider the beam is at its far end: 1 is even, 2 is twice as wide
 * @param power 0 to 1: thickens lightning arcs and their glows without touching the rest of the beam
 * @param strength 0 to 1: a weaker copy of the effect, for things like the later jumps of a chain
 */
public record Tune(int halo, int body, int core, int second, int arc, int arcCore, float spread, float power, float strength) {
    public static final Tune NONE = new Tune(-1, -1, -1, -1, -1, -1, 1, 0, 1);

    public Tune colors(int halo, int body, int core) {
        return new Tune(halo, body, core, second, arc, arcCore, spread, power, strength);
    }

    public Tune second(int v) {
        return new Tune(halo, body, core, v, arc, arcCore, spread, power, strength);
    }

    public Tune arcs(int glow, int hot) {
        return new Tune(halo, body, core, second, glow, hot, spread, power, strength);
    }

    public Tune spread(float v) {
        return new Tune(halo, body, core, second, arc, arcCore, v, power, strength);
    }

    public Tune power(float v) {
        return new Tune(halo, body, core, second, arc, arcCore, spread, v, strength);
    }

    public Tune strength(float v) {
        return new Tune(halo, body, core, second, arc, arcCore, spread, power, v);
    }
}
