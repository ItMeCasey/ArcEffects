package com.itmecasey.arceffects.core;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ForcefieldTest {
    @Test
    void defaultStyleIsAuroraVeil() {
        assertEquals(ForcefieldConfig.Style.AURORA_VEIL, ForcefieldConfig.DEFAULT.style());
        assertTrue(ForcefieldConfig.DEFAULT.rippleEnabled());
    }

    @Test
    void styleLookupMatchesSerializedAndEnumNames() {
        for (ForcefieldConfig.Style s : ForcefieldConfig.Style.values()) {
            assertEquals(s, ForcefieldConfig.Style.byName(s.name()));
            assertEquals(s, ForcefieldConfig.Style.byName(s.serializedName()));
        }
    }

    @Test
    void fluentSettersCustomizeAllAspects() {
        ForcefieldConfig cfg = ForcefieldConfig.preset(ForcefieldConfig.Style.HEX_LATTICE)
                .color(0xFF8800)
                .secondaryColor(0xFFFFFF)
                .edgeColor(0xFFCC44)
                .opacity(0.35f)
                .intensity(1.8f)
                .speed(2.0f)
                .scale(1.5f)
                .edgeWidth(0.3f)
                .edgeIntensity(2.0f)
                .fresnelStrength(1.2f)
                .thickness(0.25f)
                .ripple(false, 3.0f, 1.0f)
                .hex(ForcefieldConfig.HexParams.DEFAULT.hexScale(3.5f).lineWidth(0.12f).pulseSpeed(1.5f));

        assertEquals(0xFF8800, cfg.color());
        assertEquals(0xFFFFFF, cfg.secondaryColor());
        assertEquals(0xFFCC44, cfg.edgeColor());
        assertEquals(0.35f, cfg.opacity(), 1e-5f);
        assertEquals(1.8f, cfg.intensity(), 1e-5f);
        assertFalse(cfg.rippleEnabled());
        float[] p = cfg.activeStyleParams();
        assertEquals(3.5f, p[0], 1e-5f);
        assertEquals(0.12f, p[1], 1e-5f);
        assertEquals(1.5f, p[2], 1e-5f);
    }

    @Test
    void wallPerimeterMaskHidesInternalSeams() {
        // 3x3 single-sheet wall along X (NORTH_SOUTH), thickness 0
        List<ForcefieldMesh.Quad> quads = ForcefieldMesh.buildBox(10, 64, 5, 12, 66, 5, ForcefieldMesh.Orientation.NORTH_SOUTH, 0f);
        assertEquals(9, quads.size());

        ForcefieldMesh.Quad center = quads.stream()
                .filter(q -> q.planeUVs()[0] == 11f && q.planeUVs()[1] == 65f)
                .findFirst().orElseThrow();
        assertEquals(0, center.edgeMask(), "Center block must have zero outer edge flags");

        ForcefieldMesh.Quad bottomLeft = quads.stream()
                .filter(q -> q.planeUVs()[0] == 10f && q.planeUVs()[1] == 64f)
                .findFirst().orElseThrow();
        assertEquals(ForcefieldMesh.Quad.EDGE_MIN_U | ForcefieldMesh.Quad.EDGE_MIN_V, bottomLeft.edgeMask());

        ForcefieldMesh.Quad topRight = quads.stream()
                .filter(q -> q.planeUVs()[0] == 12f && q.planeUVs()[1] == 66f)
                .findFirst().orElseThrow();
        assertEquals(ForcefieldMesh.Quad.EDGE_MAX_U | ForcefieldMesh.Quad.EDGE_MAX_V, topRight.edgeMask());
    }

    @Test
    void volumeCullsInternalFaces() {
        // 2x1x1 volume has 10 exposed faces (not 12)
        List<ForcefieldMesh.Quad> quads = ForcefieldMesh.buildBox(0, 0, 0, 1, 0, 0, ForcefieldMesh.Orientation.VOLUME, 1f);
        assertEquals(10, quads.size());
    }
}
