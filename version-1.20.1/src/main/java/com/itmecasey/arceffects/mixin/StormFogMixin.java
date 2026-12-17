package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.CloudShader;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fog goes dark with a storm sky. */
@Mixin(FogRenderer.class)
public abstract class StormFogMixin {
    @Shadow
    private static float fogRed;
    @Shadow
    private static float fogGreen;
    @Shadow
    private static float fogBlue;

    @Inject(method = "setupColor", at = @At("TAIL"))
    private static void arceffects$storm(Camera camera, float partial, ClientLevel level, int distance, float darken, CallbackInfo info) {
        float storm = CloudShader.fogStorm();
        if (storm > 0 && level.dimensionType().hasSkyLight() && camera.getFluidInCamera() == FogType.NONE) {
            fogRed += (0.215F - fogRed) * storm;
            fogGreen += (0.235F - fogGreen) * storm;
            fogBlue += (0.245F - fogBlue) * storm;
            RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0.0F);
        }
    }
}
