package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.ArcClouds;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla's clouds sit out while Arc Effects is drawing its own. */
@Mixin(LevelRenderer.class)
public abstract class CloudRendererMixin {
    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void arceffects$hide(CallbackInfo info) {
        float generated = ArcClouds.amount();
        if (generated >= 1) {
            info.cancel();
        } else if (generated > 0) {
            RenderSystem.setShaderColor(1, 1, 1, 1 - generated);
        }
    }

    @Inject(method = "renderClouds", at = @At("RETURN"))
    private void arceffects$shown(CallbackInfo info) {
        if (ArcClouds.amount() > 0) {
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }
}
