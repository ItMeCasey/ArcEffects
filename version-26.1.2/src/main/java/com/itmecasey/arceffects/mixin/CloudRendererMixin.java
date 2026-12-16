package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.ArcClouds;
import net.minecraft.client.renderer.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla's clouds sit out while Arc Effects is drawing its own. */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    @Inject(method = {"render", "renderOit"}, at = @At("HEAD"), cancellable = true)
    private void arceffects$hide(CallbackInfo info) {
        if (ArcClouds.enabled()) {
            info.cancel();
        }
    }
}
