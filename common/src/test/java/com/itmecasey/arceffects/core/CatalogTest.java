package com.itmecasey.arceffects.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CatalogTest {
    private static final List<V> POINTS = List.of(new V(0, 1, 2), new V(2, 2, 5), new V(5, 1.5, 7));

    private static Canvas draw(Spec spec, List<V> points, double age) {
        Canvas g = new Canvas(new V(-3, 3, -3));
        double left = spec.life() <= 0 ? 1e6 : spec.life() - age;
        Catalog.draw(g, new Ctx(spec, points, age, left, 42, Ctx.World.EMPTY));
        return g;
    }

    @Test
    void presetsThatGiveOffLightGlowByDefault() {
        for (String name : List.of("plasma", "laser", "fire", "explosion", "campfire", "lightning_strike", "dome",
                "outline_arcs", "outline_storm", "outline_scan", "outline_pulse", "outline_glitch")) {
            assertTrue(Catalog.preset(name).light() > 0, name);
        }
        assertEquals("crackle", Catalog.preset("outline_storm").sound());
        assertEquals("outline_arcs", Catalog.preset("outline_scan").sound());
        assertEquals("outline_arcs", Catalog.preset("outline_pulse").sound());
        assertEquals("glitch", Catalog.preset("outline_glitch").sound());
        for (String name : List.of("water", "water_explosion", "scorch", "smoke_column", "tornado")) {
            assertEquals(0f, Catalog.preset(name).light(), name);
        }
    }

    @Test
    void quadsAreWoundOnceTowardTheCamera() {
        V a = new V(-1, -1, -5), b = new V(1, -1, -5), c = new V(1, 1, -5), d = new V(-1, 1, -5);
        Canvas front = new Canvas(V.ZERO), back = new Canvas(V.ZERO), folded = new Canvas(V.ZERO);
        front.face(a, b, c, d, 0xFFFFFF, 1, 1, 1, 1);
        back.face(d, c, b, a, 0xFFFFFF, 1, 1, 1, 1);
        folded.face(a, b, c, new V(2, -2, -5), 0xFFFFFF, 1, 1, 1, 1);
        assertEquals(4, front.glow.vertices());
        assertArrayEquals(java.util.Arrays.copyOf(front.glow.data(), 12), java.util.Arrays.copyOf(back.glow.data(), 12));
        assertEquals(8, folded.glow.vertices());
    }

    @Test
    void everyPresetDrawsFiniteGeometry() {
        Catalog.presets().forEach((name, spec) -> {
            int most = 0;
            for (double age = 1; age < 60; age += 1.7) {
                Canvas g = draw(spec, POINTS, age);
                most = Math.max(most, g.glow.vertices() + g.shade.vertices());
                for (Canvas.Buffer b : List.of(g.glow, g.shade)) {
                    assertEquals(0, b.vertices() % 4, name);
                    for (int i = 0; i < b.vertices() * 3; i++) {
                        assertTrue(Float.isFinite(b.data()[i]), name + " at age " + age);
                    }
                }
            }
            assertTrue(most > 0, name + " drew nothing");
        });
    }

    @Test
    void anchorsOnTopOfEachOtherAreSafe() {
        V p = new V(1, 1, 1);
        Catalog.presets().forEach((name, spec) -> {
            Canvas g = draw(spec, List.of(p, p), 8);
            for (int i = 0; i < g.glow.vertices() * 3; i++) {
                assertTrue(Float.isFinite(g.glow.data()[i]), name);
            }
        });
    }

    @Test
    void nothingIsDrawnAfterTheEnd() {
        Spec spec = Catalog.preset("laser");
        assertEquals(0, draw(spec, POINTS, spec.life()).glow.vertices());
    }

    @Test
    void jaggedLinesKeepTheirEnds() {
        List<V> path = Paths.jag(V.ZERO, new V(5, 0, 0), 0.3, 5, new java.util.Random(1));
        assertEquals(V.ZERO, path.get(0));
        assertEquals(new V(5, 0, 0), path.get(path.size() - 1));
    }

    @Test
    void flamesKeepTheColorTheyAreGiven() {
        for (int c : new int[] {Colors.flameDeep(0x2070FF), Colors.flameLight(0x2070FF, 0xFFE060, 0.6), Colors.flameWhite(0x2070FF, 0xFFF6C0)}) {
            assertTrue((c & 255) > (c >> 16 & 255), "blue fire turned warm: " + Integer.toHexString(c));
        }
        int orange = Colors.flameLight(0xFF6A10, 0xFFE060, 0.6);
        assertTrue((orange >> 8 & 255) > 0xA0 && (orange & 255) < 0x80, "orange fire lost its yellow");
    }

    @Test
    void everyParticleTypeDraws() {
        Motes.TYPES.forEach((id, type) -> {
            Motes motes = new Motes();
            motes.add(type, new V(0, 0.1, 0.35), new V(0.02, 0.03, 0), -1, 1, null);
            motes.tick((x, y, z) -> false);
            motes.tick((x, y, z) -> false);
            Canvas g = new Canvas(V.ZERO);
            motes.draw(g, 0.5f);
            assertTrue(g.glow.vertices() + g.shade.vertices() > 0, id + " drew nothing");
            for (int i = 0; i < g.glow.vertices() * 3; i++) {
                assertTrue(Float.isFinite(g.glow.data()[i]), id);
            }
        });
    }

    @Test
    void aBeamCanBeWiderAtItsFarEndAndTakeItsOwnColors() {
        // wide enough that no part of it is drawn with fewer quads for being small on screen
        Spec spec = Catalog.preset("laser").without(Spec.END_GLOW | Spec.SOURCE_GLOW).width(8);
        Canvas plain = draw(spec, POINTS, 8), wide = draw(spec.tune(Tune.NONE.spread(3).colors(0x00FF00, 0x00FF00, 0x00FF00)), POINTS, 8);
        assertEquals(plain.glow.vertices(), wide.glow.vertices());
        for (int i = 0; i < wide.glow.vertices(); i++) {
            assertEquals(0, wide.glow.colors()[i] >> 16 & 255, "red in a green beam");
        }
    }

    @Test
    void ricochetReflects() {
        Ctx.World wall = (from, to) -> from.x() < 3 && to.x() > 3
                ? new Ctx.Hit(from.lerp(to, (3 - from.x()) / (to.x() - from.x())), new V(-1, 0, 0)) : null;
        Spec spec = Catalog.preset("ricochet");
        List<V> path = Paths.ALL.get("ricochet").strands(new Ctx(spec, List.of(V.ZERO, new V(6, 0, 6)), 5, 10, 1, wall)).get(0);
        assertTrue(path.stream().allMatch(v -> v.x() < 3));
        assertTrue(path.get(path.size() - 1).x() < 1);
    }

    @Test
    void nothingIsBuiltBehindTheCamera() {
        Catalog.presets().forEach((name, spec) -> {
            Canvas g = new Canvas(new V(0, 0, -500));
            g.view(new V(0, 0, -1), 1.2);
            Catalog.draw(g, new Ctx(spec, POINTS, 8, 1000, 1, Ctx.World.EMPTY));
            assertEquals(0, g.glow.vertices() + g.shade.vertices(), name);
        });
    }

    @Test
    void shadeIsDrawnFarthestFirst() {
        Canvas g = new Canvas(V.ZERO);
        for (double z : new double[] {5, 40, 12, 25}) {
            g.puff(g.shade, new V(0, 0, -z), 1, 0xFFFFFF, 0xFFFFFF, 0.3, 0, false);
        }
        g.shade.sort();
        double last = Double.MAX_VALUE;
        for (int q = 0; q < g.shade.vertices() / 4; q++) {
            double z = -g.shade.data()[g.shade.quad(q) * 3 + 2];
            assertTrue(z < last + 1.5);
            last = Math.min(last, z);
        }
    }
}
