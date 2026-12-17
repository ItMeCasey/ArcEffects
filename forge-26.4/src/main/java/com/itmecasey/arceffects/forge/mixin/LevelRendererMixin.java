package com.itmecasey.arceffects.forge.mixin;

import com.itmecasey.arceffects.client.EffectManager;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forge has no event for adding level geometry, so effects join after the level's own features. */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
    @Inject(method = "submitFeatures", at = @At("TAIL"))
    private void arceffects$effects(LevelRenderState state, SubmitNodeCollector collector, boolean flag, CallbackInfo info) {
        EffectManager.submit(new PoseStack(), collector, state.cameraRenderState.pos, state.cameraRenderState.viewRotationMatrix,
                Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }
}
