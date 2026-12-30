package com.itmecasey.arceffects.api.client;

import com.itmecasey.arceffects.client.WorldFxShader;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Public client-side API for spawning the 4 world-space procedural shader effects:
 * Sonar scanner pulse, Volumetric light shafts, Ground mist &amp; steam vents, and Water caustics &amp; ripples.
 */
public final class WorldFxApi {
    private WorldFxApi() {
    }

    public static UUID sonar(UUID id, BlockPos center, int radius, int primaryColor, int oreAccentColor,
                             float opacity, float intensity, float speed, boolean loop) {
        UUID key = id != null ? id : UUID.randomUUID();
        WorldFxShader.putSonar(key, center, radius, primaryColor, oreAccentColor, opacity, intensity, speed, loop);
        return key;
    }

    public static UUID lightShaft(UUID id, Vec3 top, float length, float width, float tiltX, float tiltZ,
                                  int primaryColor, int dustColor, float opacity, float intensity, float speed) {
        UUID key = id != null ? id : UUID.randomUUID();
        WorldFxShader.putLightShaft(key, top, length, width, tiltX, tiltZ, primaryColor, dustColor, opacity, intensity, speed);
        return key;
    }

    public static UUID mist(UUID id, Vec3 center, float radius, float height, int mistColor, int emberColor,
                            float opacity, float intensity, float speed, boolean includeVent) {
        UUID key = id != null ? id : UUID.randomUUID();
        WorldFxShader.putMist(key, center, radius, height, mistColor, emberColor, opacity, intensity, speed, includeVent);
        return key;
    }

    public static UUID waterFx(UUID id, Vec3 center, float radius, int primaryColor, int highlightColor,
                               float opacity, float intensity, float speed, boolean ripples) {
        UUID key = id != null ? id : UUID.randomUUID();
        WorldFxShader.putWaterFx(key, center, radius, primaryColor, highlightColor, opacity, intensity, speed, ripples);
        return key;
    }

    public static void remove(UUID id) {
        WorldFxShader.remove(id);
    }

    public static void clear() {
        WorldFxShader.clear();
    }
}
