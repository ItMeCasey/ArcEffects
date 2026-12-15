package com.itmecasey.arceffects.core;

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
    void everyPresetDrawsFiniteGeometry() {
        Catalog.presets().forEach((name, spec) -> {
            int most = 0;
            for (double age = 1; age < 60; age += 1.7) {
                Canvas g = draw(spec, POINTS, age);
                most = Math.max(most, g.glow.vertices());
                for (Canvas.Buffer b : List.of(g.glow, g.shade)) {
                    assertEquals(0, b.vertices() % 4, name);
                    for (int i = 0; i < b.vertices() * 7; i++) {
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
            for (int i = 0; i < g.glow.vertices() * 7; i++) {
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
    void ricochetReflects() {
        Ctx.World wall = (from, to) -> from.x() < 3 && to.x() > 3
                ? new Ctx.Hit(from.lerp(to, (3 - from.x()) / (to.x() - from.x())), new V(-1, 0, 0)) : null;
        Spec spec = Catalog.preset("ricochet");
        List<V> path = Paths.ALL.get("ricochet").strands(new Ctx(spec, List.of(V.ZERO, new V(6, 0, 6)), 5, 10, 1, wall)).get(0);
        assertTrue(path.stream().allMatch(v -> v.x() < 3));
        assertTrue(path.get(path.size() - 1).x() < 1);
    }
}
