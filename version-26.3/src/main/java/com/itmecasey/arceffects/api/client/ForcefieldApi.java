package com.itmecasey.arceffects.api.client;

import com.itmecasey.arceffects.client.ForcefieldShader;
import com.itmecasey.arceffects.core.ForcefieldConfig;
import com.itmecasey.arceffects.core.ForcefieldMesh;
import java.util.Collection;
import java.util.UUID;

/**
 * Public client-side API for registering and managing continuous multi-block Energy Forcefields
 * (fences, barriers, windows, walls) with seamless world-space rendering and full per-style customization.
 */
public final class ForcefieldApi {
    private ForcefieldApi() {
    }

    /** Creates or replaces a multi-block forcefield from arbitrary connected block positions. */
    public static UUID show(UUID id, Collection<ForcefieldMesh.Cell> cells,
                            ForcefieldMesh.Orientation orientation, ForcefieldConfig config) {
        UUID key = id != null ? id : UUID.randomUUID();
        ForcefieldShader.put(key, cells, orientation, config);
        return key;
    }

    /** Creates or replaces a rectangular multi-block forcefield wall, pane, or horizontal barrier. */
    public static UUID showBox(UUID id, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                               ForcefieldMesh.Orientation orientation, ForcefieldConfig config) {
        UUID key = id != null ? id : UUID.randomUUID();
        ForcefieldShader.putBox(key, minX, minY, minZ, maxX, maxY, maxZ, orientation, config);
        return key;
    }

    /** Creates or replaces a hemispherical dome forcefield supporting all 4 styles and edge/ripple shaders. */
    public static UUID showDome(UUID id, float cx, float baseY, float cz, float radius, ForcefieldConfig config) {
        UUID key = id != null ? id : UUID.randomUUID();
        ForcefieldShader.putDome(key, cx, baseY, cz, radius, config);
        return key;
    }

    /** Creates or replaces a horizontal hard-light landing pad centered at {@code (cx, y, cz)}. */
    public static UUID showPad(UUID id, int cx, int y, int cz, int radius, ForcefieldConfig config) {
        UUID key = id != null ? id : UUID.randomUUID();
        ForcefieldShader.putPad(key, cx, y, cz, radius, config);
        return key;
    }

    /** Live-updates style, colors, opacity, intensity, speed, ripple, or per-style parameters without rebuilding geometry. */
    public static boolean update(UUID id, ForcefieldConfig config) {
        return ForcefieldShader.updateConfig(id, config);
    }

    /** Removes a forcefield by id. */
    public static void remove(UUID id) {
        ForcefieldShader.remove(id);
    }

    /** Removes all active client forcefields. */
    public static void clear() {
        ForcefieldShader.clear();
    }
}
