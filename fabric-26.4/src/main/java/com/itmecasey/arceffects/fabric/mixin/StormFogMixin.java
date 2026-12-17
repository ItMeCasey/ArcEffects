package com.itmecasey.arceffects.fabric.mixin;

import com.itmecasey.arceffects.client.CloudShader;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fog goes dark with a storm sky. */
@Mixin(FogRenderer.class)
public class StormFogMixin {
    @Inject(method = "computeFogColor", at = @At("TAIL"))
    private void arceffects$storm(Camera camera, float partial, ClientLevel level, int distance, float darken, Vector4f color, CallbackInfo info) {
        float storm = CloudShader.fogStorm();
        if (storm > 0 && level.dimensionType().hasSkyLight()) {
            color.x += (0.215F - color.x) * storm;
            color.y += (0.235F - color.y) * storm;
            color.z += (0.245F - color.z) * storm;
        }
    }
}
