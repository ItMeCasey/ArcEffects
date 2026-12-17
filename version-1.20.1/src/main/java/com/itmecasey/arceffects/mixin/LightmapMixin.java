package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.CloudShader;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A storm overhead takes most of the daylight off the ground. Block light is left alone, so torches still shine. */
@Mixin(LightTexture.class)
public abstract class LightmapMixin {
    @Redirect(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getSkyDarken(F)F"))
    private float arceffects$storm(ClientLevel level, float always, float partialTicks) {
        return CloudShader.skyLight(level.getSkyDarken(always), partialTicks);
    }
}
