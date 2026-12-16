package com.itmecasey.arceffects.fabric.mixin;

import com.itmecasey.arceffects.client.ScreenFx;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The FOV kick; Fabric has no event for it. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void arceffects$fov(CallbackInfoReturnable<Double> info) {
        info.setReturnValue(info.getReturnValueD() + ScreenFx.fov());
    }
}
