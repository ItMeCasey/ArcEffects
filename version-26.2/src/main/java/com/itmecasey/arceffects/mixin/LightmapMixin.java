package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.CloudShader;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A storm overhead takes most of the daylight off the ground. Block light is left alone, so torches still shine. */
@Mixin(LightmapRenderStateExtractor.class)
public class LightmapMixin {
    @Inject(method = "extract", at = @At("RETURN"))
    private void arceffects$storm(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
        if (state.needsUpdate) {
            state.skyFactor = CloudShader.skyLight(state.skyFactor, partialTicks);
        }
    }
}
