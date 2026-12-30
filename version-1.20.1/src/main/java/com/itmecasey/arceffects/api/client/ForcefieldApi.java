package com.itmecasey.arceffects.api.client;

import com.itmecasey.arceffects.client.ForcefieldShader;
import com.itmecasey.arceffects.core.ForcefieldConfig;
import com.itmecasey.arceffects.core.ForcefieldMesh;
import java.util.Collection;
import java.util.UUID;

/**
 * Public client-side API for registering and managing continuous multi-block Energy Forcefields
 * (fences, barriers, windows, domes, bridges, pads) with seamless world-space rendering.
 */
public final class ForcefieldApi {
    private ForcefieldApi() {
    }

    public static UUID show(UUID id, Collection<ForcefieldMesh.Cell> cells,
                            ForcefieldMesh.Orientation orientation, ForcefieldConfig config) {
        UUID key = id != null ? id : UUID.randomUUID();
        ForcefieldShader.put(key, cells, orientation, config);
        return key;
    }

    public static UUID showBox(UUID id, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                               ForcefieldMesh.Orientation orientation, ForcefieldConfig config) {
        UUID key = id != null ? id : UUID.randomUUID();
        ForcefieldShader.putBox(key, minX, minY, minZ, maxX, maxY, maxZ, orientation, config);
        return key;
    }

    public static UUID showDome(UUID id, float cx, float baseY, float cz, float radius, ForcefieldConfig config) {
        UUID key = id != null ? id : UUID.randomUUID();
        ForcefieldShader.putDome(key, cx, baseY, cz, radius, config);
        return key;
    }

    public static UUID showPad(UUID id, int cx, int y, int cz, int radius, ForcefieldConfig config) {
        UUID key = id != null ? id : UUID.randomUUID();
        ForcefieldShader.putPad(key, cx, y, cz, radius, config);
        return key;
    }

    public static boolean update(UUID id, ForcefieldConfig config) {
        return ForcefieldShader.updateConfig(id, config);
    }

    public static void remove(UUID id) {
        ForcefieldShader.remove(id);
    }

    public static void clear() {
        ForcefieldShader.clear();
    }
}
