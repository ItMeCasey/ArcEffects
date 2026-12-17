package com.itmecasey.arceffects.fabric.mixin;

import com.itmecasey.arceffects.client.EffectManager;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws shader effects after the level's other translucent features. */
@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
public class EffectPassMixin {
    @Inject(method = "executeTranslucent", at = @At("TAIL"))
    private void arceffects$effects(CallbackInfo info) {
        EffectManager.drawInLevel();
    }
}
