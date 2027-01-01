package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.EffectManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Refreshes active dissolve/materialize cut planes before entities and block entities are extracted for the frame. */
@Mixin(GameRenderer.class)
public class DissolveFrameMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void arceffects$prepareDissolve(CallbackInfo info) {
        EffectManager.prepareFrame(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }
}
