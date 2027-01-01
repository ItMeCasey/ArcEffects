package com.itmecasey.arceffects.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Every effect by id, and the ready-made beams. */
public final class Catalog {
    private Catalog() {
    }

    @FunctionalInterface
    public interface Effect {
        void draw(Canvas g, Ctx c);
    }

    private static final Map<String, Effect> EFFECTS = new LinkedHashMap<>();
    private static final Map<String, Spec> PRESETS = new LinkedHashMap<>();

    static {
        EFFECTS.put("beam", Catalog::beam);
        Areas.register(EFFECTS);
        Attached.register(EFFECTS);

        PRESETS.put("plasma", Spec.beam("wave", "plasma", 0xFF2E5C));
        PRESETS.put("lightning", Spec.beam("straight", "lightning", 0x28BFFF));
        PRESETS.put("laser", Spec.beam("straight", "laser", 0xFF2020));
        PRESETS.put("helix", Spec.beam("helix", "laser", 0xFFA21F).width(1.25f));
        PRESETS.put("railgun", Spec.beam("straight", "railgun", 0x4C7DFF).life(28));
        PRESETS.put("tether", Spec.beam("sag", "tether", 0x3DFF9A));
        PRESETS.put("drain", Spec.beam("bezier", "motes", 0xE0306A));
        PRESETS.put("tractor", Spec.beam("straight", "rings", 0x42E8E0).without(Spec.END_GLOW));
        PRESETS.put("glitch", Spec.beam("straight", "glitch", 0xC040FF));
        PRESETS.put("chain", Spec.beam("chain", "lightning", 0x28BFFF).life(30));
        PRESETS.put("bezier", Spec.beam("bezier", "plasma", 0x9B5CFF));
        PRESETS.put("ricochet", Spec.beam("ricochet", "laser", 0x60FF30).count(3));
        PRESETS.put("fire", Spec.beam("wave", "fire", 0xFF6A10).with(Spec.DRAW_ON).life(90));
        PRESETS.put("water", Spec.beam("wave", "water", 0x2F8FFF).with(Spec.DRAW_ON).life(90));
        PRESETS.put("flamethrower", Spec.beam("straight", "flamethrower", 0xFF6A0A).without(Spec.END_GLOW).life(120));
        PRESETS.put("orbs", Spec.beam("bezier", "laser", 0xFFC63A).with(Spec.ORBS));
        EFFECTS.keySet().stream().filter(id -> !id.equals("beam")).forEach(id -> PRESETS.put(id, Areas.preset(id)));
        EFFECTS.put("flame", Flames::draw);
        EFFECTS.put("explosion", Explosions::draw);
        PRESETS.put("explosion", Explosions.preset("", 2.2f, 70));
        PRESETS.put("mushroom", Explosions.preset("mushroom", 3.2f, 130));
        EFFECTS.put("water_explosion", Splashes::draw);
        PRESETS.put("water_explosion", Splashes.preset(1.8f, 70));
        Shots.register(EFFECTS, PRESETS);
        Weather.register(EFFECTS, PRESETS);
        Classic.register(EFFECTS, PRESETS);
        PRESETS.put("candle", Flames.preset("candle", 0.2f));
        PRESETS.put("torch", Flames.preset("torch", 0.5f));
        PRESETS.put("campfire", Flames.preset("campfire", 1.25f));
        PRESETS.put("bonfire", Flames.preset("bonfire", 2.5f));
        // parts for authored effects: effects like any other, but not presets
        Parts.register(EFFECTS);
    }

    static {
        // every preset sounds like itself, or borrows the closest matching loop
        PRESETS.replaceAll((name, spec) -> spec.sound(defaultSound(name)));
        // the ones made of light, fire or electricity light up the blocks around them; water, smoke and stains do not
        PRESETS.replaceAll((name, spec) -> spec.light(defaultLight(name)));
    }

    private static String defaultSound(String preset) {
        return switch (preset) {
            case "smoke_column" -> "";
            case "outline_storm" -> "crackle";
            case "outline_scan", "outline_pulse" -> "outline_arcs";
            case "outline_glitch" -> "glitch";
            default -> Classic.is(preset) ? "" : preset;
        };
    }

    private static float defaultLight(String preset) {
        return switch (preset) {
            case "mushroom", "lightning_strike" -> 16;
            case "bonfire" -> 14;
            case "explosion" -> 12;
            case "campfire" -> 10;
            case "flamethrower" -> 9;
            case "fire", "pillar", "torch" -> 8;
            case "lightning", "chain", "railgun", "shockwave", "burst", "dome", "vortex", "portal" -> 6;
            case "plasma", "bezier", "helix", "ground_crawl", "charge_up", "outline_storm", "outline_pulse" -> 5;
            case "laser", "tether", "drain", "tractor", "glitch", "ricochet", "orbs", "web", "crackle", "outline_arcs",
                    "outline_scan", "outline_glitch", "orbit", "dissolve", "materialize", "candle", "pulse" -> 4;
            case "trail", "bullet" -> 3;
            default -> 0;
        };
    }

    /** Ready-made specs by name, in gallery order. */
    public static Map<String, Spec> presets() {
        return Collections.unmodifiableMap(PRESETS);
    }

    public static Spec preset(String name) {
        Spec spec = PRESETS.get(name);
        if (spec == null) {
            throw new IllegalArgumentException("No Arc Effects preset called " + name);
        }
        return spec;
    }

    /** Whether any part of the effect, or of the light it throws, could be on screen. Generous: it only has to never say no wrongly. */
    static boolean mayBeSeen(Canvas g, Ctx c) {
        if (c.points().isEmpty()) {
            return true;
        }
        double minX = 1e9, minY = 1e9, minZ = 1e9, maxX = -1e9, maxY = -1e9, maxZ = -1e9;
        for (V p : c.points()) {
            minX = Math.min(minX, p.x());
            minY = Math.min(minY, p.y());
            minZ = Math.min(minZ, p.z());
            maxX = Math.max(maxX, p.x());
            maxY = Math.max(maxY, p.y());
            maxZ = Math.max(maxZ, p.z());
        }
        Spec s = c.spec();
        double span = Math.sqrt((maxX - minX) * (maxX - minX) + (maxY - minY) * (maxY - minY) + (maxZ - minZ) * (maxZ - minZ));
        double reach = span / 2 + 6 + s.light() + s.radius() * 3.5 + s.width() * 2 * Math.max(1, s.tune().spread());
        if (s.effect().equals("pillar")) {
            reach += 45;
        } else if (s.path().equals("ricochet")) {
            reach += span * 2;
        } else if (s.effect().equals("beam")) {
            reach += span * 0.5;
        }
        V eye = g.camera();
        return g.inView((minX + maxX) / 2 - eye.x(), (minY + maxY) / 2 - eye.y(), (minZ + maxZ) / 2 - eye.z(), reach);
    }

    public static void draw(Canvas g, Ctx c) {
        if (!mayBeSeen(g, c)) {
            return;
        }
        Effect effect = EFFECTS.get(c.spec().effect());
        // the classic beams do their own fading
        if (effect != null && !c.points().isEmpty() && (Classic.is(c.spec().effect()) || c.fade() > 0.002)) {
            effect.draw(g, c);
        }
    }

    private static void beam(Canvas g, Ctx c) {
        if (c.points().size() < 2) {
            return;
        }
        Spec s = c.spec();
        Paths.Path path = Paths.ALL.getOrDefault(s.path(), Paths.ALL.get("straight"));
        Styles.Style style = Styles.ALL.getOrDefault(s.style(), Styles.ALL.get("plasma"));
        double alpha = c.fade();
        if (s.has(Spec.PULSE)) {
            alpha *= 0.75 + 0.25 * Math.sin(c.time() * 0.5);
        }
        Tune tune = s.tune();
        g.shape(1, tune.spread(), tune.halo(), tune.body(), tune.core());
        alpha *= tune.strength();
        List<List<V>> strands = path.strands(c);
        V end = null;
        for (List<V> strand : strands) {
            if (strand.size() < 2) {
                continue;
            }
            List<V> shown = strand;
            if (s.has(Spec.DRAW_ON)) {
                double reach = Ctx.smooth(c.age() / 6);
                shown = new java.util.ArrayList<>();
                for (int i = 0; i <= 32; i++) {
                    shown.add(Paths.along(strand, reach * i / 32));
                }
            }
            style.draw(g, c, shown, s.width(), alpha);
            if (s.path().equals("ricochet")) {
                for (int i = 1; i + 1 < shown.size(); i++) {
                    V in = shown.get(i).sub(shown.get(i - 1)).norm(), out = shown.get(i + 1).sub(shown.get(i)).norm();
                    if (in.dot(out) < 0.99) {
                        g.spark(shown.get(i), 0.34 * s.width(), c.color(), alpha);
                    }
                }
            }
            end = shown.get(shown.size() - 1);
            if (s.has(Spec.ORBS)) {
                for (int i = 0; i < c.count(4); i++) {
                    double t = Styles.frac(c.time() * 0.025 + i / (double) c.count(4));
                    g.spark(Paths.along(shown, t), 0.3 * s.width(), c.color(), alpha * Paths.pinned(t));
                }
            }
            // ricochets flash where they bounce
            if (s.path().equals("ricochet") || s.path().equals("chain")) {
                g.spark(end, 0.3 * s.width(), c.color(), alpha);
            }
        }
        g.shape(1, 1, -1, -1, -1);
        if (end == null) {
            return;
        }
        if (s.has(Spec.SOURCE_GLOW)) {
            g.spark(c.a(), 0.22 * s.width(), c.color(), alpha);
        }
        if (s.has(Spec.END_GLOW)) {
            g.spark(end, 0.5 * s.width() * (0.93 + 0.07 * Math.sin(c.time() * 1.7)), c.color(), alpha);
        }
        if (s.has(Spec.SPARKS)) {
            sparks(g, c, end, alpha);
        }
    }

    private static void sparks(Canvas g, Ctx c, V at, double alpha) {
        for (int i = 0; i < 9; i++) {
            double clock = c.time() / 7 + i / 9.0;
            double t = Styles.frac(clock);
            Random r = c.random(i * 131L + (long) Math.floor(clock));
            V v = new V(r.nextDouble() * 2 - 1, r.nextDouble() * 1.4, r.nextDouble() * 2 - 1).norm().mul(1.3);
            java.util.function.DoubleFunction<V> pos = x -> at.add(v.mul(x)).add(0, -1.6 * x * x, 0);
            g.stroke(List.of(pos.apply(t * 0.7), pos.apply(Math.max(0, t * 0.7 - 0.09))), c.color(), u -> 0.02 * (1 - u * 0.8),
                    u -> alpha * (1 - t) * (1 - u));
        }
    }
}
