package com.itmecasey.arceffects.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure-Java mesh builder for seamless multi-block Energy Forcefields.
 * <p>
 * Responsibilities:
 * <ul>
 *   <li>Face culling between adjacent forcefield blocks so internal seams produce zero overlapping alpha or Z-fighting.</li>
 *   <li>Connected-component outer-edge masking so the bright perimeter highlight appears ONLY on the outer border of the
 *       multi-block sheet, never on internal block boundaries.</li>
 *   <li>Continuous world-space plane coordinates so shaders render seamlessly across any number of blocks.</li>
 *   <li>Single-sheet or thin-pane geometry (fences, barriers, windows) via orientation and thickness.</li>
 * </ul>
 */
public final class ForcefieldMesh {
    public enum Orientation {
        /** Wall running along the X axis (faces point NORTH/SOUTH, +/-Z). */
        NORTH_SOUTH,
        /** Wall running along the Z axis (faces point EAST/WEST, +/-X). */
        EAST_WEST,
        /** Flat horizontal barrier (faces point UP/DOWN, +/-Y). */
        HORIZONTAL,
        /** Full 3D connected volume with internal face culling. */
        VOLUME
    }

    public record Cell(int x, int y, int z) {
    }

    /**
     * One rendered quad with world-space corners, outward normal, continuous plane-space UV bounds,
     * and outer-edge bitmask ({@code bit 0 = -U, bit 1 = +U, bit 2 = -V, bit 3 = +V}).
     *
     * @param x vertices in world coordinates: 4 corners {@code [0..3]}, each {@code (x, y, z)}
     */
    public record Quad(
            float[] positions,
            float[] planeUVs,
            float nx, float ny, float nz,
            int edgeMask,
            float width,
            float height
    ) {
        public static final int EDGE_MIN_U = 1;
        public static final int EDGE_MAX_U = 2;
        public static final int EDGE_MIN_V = 4;
        public static final int EDGE_MAX_V = 8;
    }

    private ForcefieldMesh() {
    }

    /** Builds a rectangular wall/pane/sheet spanning {@code [minX..maxX, minY..maxY, minZ..maxZ]} inclusive. */
    public static List<Quad> buildBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                      Orientation orientation, float thickness) {
        Set<Cell> cells = new HashSet<>();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cells.add(new Cell(x, y, z));
                }
            }
        }
        return build(cells, orientation, thickness);
    }

    /**
     * Builds culled quads for an arbitrary set of connected forcefield block cells.
     * Adjacent blocks within {@code cells} merge seamlessly with zero internal faces or seam glow.
     */
    public static List<Quad> build(Collection<Cell> cellCollection, Orientation orientation, float thickness) {
        Set<Cell> cells = cellCollection instanceof Set<Cell> s ? s : new HashSet<>(cellCollection);
        List<Quad> out = new ArrayList<>();
        if (cells.isEmpty()) {
            return out;
        }
        float t = Math.max(0f, Math.min(1f, thickness));
        float half = t * 0.5f;

        if (orientation == Orientation.NORTH_SOUTH) {
            for (Cell c : cells) {
                int mask = edgeMask(cells, c, -1, 0, 0, 1, 0, 0, 0, -1, 0, 0, 1, 0);
                float zCenter = c.z + 0.5f;
                // South (+Z) face: U = +X, V = +Y
                out.add(quadNS(c.x, c.y, zCenter + half, 1f, mask));
                // North (-Z) face (if pane has thickness > 0, emit back face too)
                if (t > 0.001f) {
                    out.add(quadNS(c.x, c.y, zCenter - half, -1f, mask));
                }
            }
        } else if (orientation == Orientation.EAST_WEST) {
            for (Cell c : cells) {
                int mask = edgeMask(cells, c, 0, 0, -1, 0, 0, 1, 0, -1, 0, 0, 1, 0);
                float xCenter = c.x + 0.5f;
                // East (+X) face: U = +Z, V = +Y
                out.add(quadEW(xCenter + half, c.y, c.z, 1f, mask));
                if (t > 0.001f) {
                    out.add(quadEW(xCenter - half, c.y, c.z, -1f, mask));
                }
            }
        } else if (orientation == Orientation.HORIZONTAL) {
            for (Cell c : cells) {
                int mask = edgeMask(cells, c, -1, 0, 0, 1, 0, 0, 0, 0, -1, 0, 0, 1);
                float yCenter = c.y + 0.5f;
                // Top (+Y) face: U = +X, V = +Z
                out.add(quadHZ(c.x, yCenter + half, c.z, 1f, mask));
                if (t > 0.001f) {
                    out.add(quadHZ(c.x, yCenter - half, c.z, -1f, mask));
                }
            }
        } else {
            // VOLUME: full 6-direction neighbor culling
            for (Cell c : cells) {
                if (!cells.contains(new Cell(c.x, c.y, c.z + 1))) {
                    int m = edgeMask(cells, c, -1, 0, 0, 1, 0, 0, 0, -1, 0, 0, 1, 0);
                    out.add(quadNS(c.x, c.y, c.z + 1f, 1f, m));
                }
                if (!cells.contains(new Cell(c.x, c.y, c.z - 1))) {
                    int m = edgeMask(cells, c, -1, 0, 0, 1, 0, 0, 0, -1, 0, 0, 1, 0);
                    out.add(quadNS(c.x, c.y, c.z, -1f, m));
                }
                if (!cells.contains(new Cell(c.x + 1, c.y, c.z))) {
                    int m = edgeMask(cells, c, 0, 0, -1, 0, 0, 1, 0, -1, 0, 0, 1, 0);
                    out.add(quadEW(c.x + 1f, c.y, c.z, 1f, m));
                }
                if (!cells.contains(new Cell(c.x - 1, c.y, c.z))) {
                    int m = edgeMask(cells, c, 0, 0, -1, 0, 0, 1, 0, -1, 0, 0, 1, 0);
                    out.add(quadEW(c.x, c.y, c.z, -1f, m));
                }
                if (!cells.contains(new Cell(c.x, c.y + 1, c.z))) {
                    int m = edgeMask(cells, c, -1, 0, 0, 1, 0, 0, 0, 0, -1, 0, 0, 1);
                    out.add(quadHZ(c.x, c.y + 1f, c.z, 1f, m));
                }
                if (!cells.contains(new Cell(c.x, c.y - 1, c.z))) {
                    int m = edgeMask(cells, c, -1, 0, 0, 1, 0, 0, 0, 0, -1, 0, 0, 1);
                    out.add(quadHZ(c.x, c.y, c.z, -1f, m));
                }
            }
        }
        return out;
    }

    private static int edgeMask(Set<Cell> cells, Cell c,
                                int minUx, int minUy, int minUz,
                                int maxUx, int maxUy, int maxUz,
                                int minVx, int minVy, int minVz,
                                int maxVx, int maxVy, int maxVz) {
        int mask = 0;
        if (!cells.contains(new Cell(c.x + minUx, c.y + minUy, c.z + minUz))) mask |= Quad.EDGE_MIN_U;
        if (!cells.contains(new Cell(c.x + maxUx, c.y + maxUy, c.z + maxUz))) mask |= Quad.EDGE_MAX_U;
        if (!cells.contains(new Cell(c.x + minVx, c.y + minVy, c.z + minVz))) mask |= Quad.EDGE_MIN_V;
        if (!cells.contains(new Cell(c.x + maxVx, c.y + maxVy, c.z + maxVz))) mask |= Quad.EDGE_MAX_V;
        return mask;
    }

    private static Quad quadNS(float x, float y, float z, float nz, int edgeMask) {
        // Always keep consistent (u, v) = (x, y) world-space mapping
        float[] pos = {
                x, y, z,
                x + 1f, y, z,
                x + 1f, y + 1f, z,
                x, y + 1f, z
        };
        float[] uv = {
                x, y,
                x + 1f, y,
                x + 1f, y + 1f,
                x, y + 1f
        };
        return new Quad(pos, uv, 0f, 0f, nz, edgeMask, 1f, 1f);
    }

    private static Quad quadEW(float x, float y, float z, float nx, int edgeMask) {
        float[] pos = {
                x, y, z,
                x, y, z + 1f,
                x, y + 1f, z + 1f,
                x, y + 1f, z
        };
        float[] uv = {
                z, y,
                z + 1f, y,
                z + 1f, y + 1f,
                z, y + 1f
        };
        return new Quad(pos, uv, nx, 0f, 0f, edgeMask, 1f, 1f);
    }

    private static Quad quadHZ(float x, float y, float z, float ny, int edgeMask) {
        float[] pos = {
                x, y, z,
                x + 1f, y, z,
                x + 1f, y, z + 1f,
                x, y, z + 1f
        };
        float[] uv = {
                x, z,
                x + 1f, z,
                x + 1f, z + 1f,
                x, z + 1f
        };
        return new Quad(pos, uv, 0f, ny, 0f, edgeMask, 1f, 1f);
    }
}
