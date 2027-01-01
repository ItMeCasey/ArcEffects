package com.itmecasey.arceffects.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DissolveClipperTest {
    private record Vtx(float x, float y, float z, int argb, float u, float v, int light) {
    }

    private static List<Vtx> clipQuad(float cut, float[][] verts) {
        DissolveClipper clipper = new DissolveClipper().configure(0f, 1f, 0f, cut, DissolveClipper.hotRimColor(0xC060FF), true);
        List<Vtx> out = new ArrayList<>();
        DissolveClipper.Sink sink = (x, y, z, argb, u, v, overlay, light, nx, ny, nz) -> out.add(new Vtx(x, y, z, argb, u, v, light));
        for (float[] p : verts) {
            clipper.pushVertex(p[0], p[1], p[2], 0xFF405060, p[3], p[4], 0, 0x00200020, 0f, 0f, 1f, sink);
        }
        return out;
    }

    @Test
    void planeScheduleMatchesScanSweep() {
        assertEquals(1f, DissolveClipper.planeFor(false, 0.0), 1e-5f);
        assertEquals(0.5f, DissolveClipper.planeFor(false, 0.375), 1e-5f);
        assertEquals(0f, DissolveClipper.planeFor(false, 0.75), 1e-5f);
        assertEquals(0f, DissolveClipper.planeFor(false, 0.95), 1e-5f);

        assertEquals(0f, DissolveClipper.planeFor(true, 0.0), 1e-5f);
        assertEquals(0.5f, DissolveClipper.planeFor(true, 0.375), 1e-5f);
        assertEquals(1f, DissolveClipper.planeFor(true, 0.75), 1e-5f);
        assertEquals(1f, DissolveClipper.planeFor(true, 0.95), 1e-5f);
    }

    @Test
    void quadAboveCutIsDiscarded() {
        float[][] quad = {{0, 1, 0, 0, 0}, {1, 1, 0, 1, 0}, {1, 2, 0, 1, 1}, {0, 2, 0, 0, 1}};
        assertEquals(0, clipQuad(0.5f, quad).size());
    }

    @Test
    void quadBelowCutPassesUnchanged() {
        float[][] quad = {{0, 0, 0, 0, 0}, {1, 0, 0, 1, 0}, {1, 0.3f, 0, 1, 1}, {0, 0.3f, 0, 0, 1}};
        List<Vtx> out = clipQuad(1.0f, quad);
        assertEquals(4, out.size());
        assertEquals(0xFF405060, out.get(0).argb());
    }

    @Test
    void verticalWallQuadClipsExactlyAtCutWithGlowingRim() {
        float[][] quad = {{0, 0, 0, 0, 1}, {1, 0, 0, 1, 1}, {1, 1, 0, 1, 0}, {0, 1, 0, 0, 0}};
        List<Vtx> out = clipQuad(0.4f, quad);
        assertEquals(4, out.size());
        for (Vtx v : out) {
            assertTrue(v.y() <= 0.4001f, "vertex above cut: " + v.y());
        }
        assertEquals(0.4f, out.get(2).y(), 1e-5f);
        assertEquals(0.6f, out.get(2).v(), 1e-5f);
        assertEquals(240, out.get(2).light() & 0xFFFF);
    }

    @Test
    void diagonalQuadWithThreeVerticesBelowEmitsTwoQuads() {
        float[][] quad = {{0, 0, 0, 0, 0}, {1, 0.2f, 0, 1, 0}, {1, 0.8f, 0, 1, 1}, {0, 0.3f, 0, 0, 1}};
        List<Vtx> out = clipQuad(0.5f, quad);
        assertEquals(8, out.size());
        for (Vtx v : out) {
            assertTrue(v.y() <= 0.5001f);
        }
    }
}
