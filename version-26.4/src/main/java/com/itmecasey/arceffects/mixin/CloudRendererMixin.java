package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.ArcClouds;
import net.minecraft.client.renderer.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla's clouds sit out while Arc Effects is drawing its own. */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    @Inject(method = {"render", "renderOit"}, at = @At("HEAD"), cancellable = true)
    private void arceffects$hide(CallbackInfo info) {
        if (ArcClouds.amount() >= 1) {
            info.cancel();
        }
    }

    /** While generated clouds ease in or out, the game's own have whatever they leave. */
    @ModifyVariable(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int arceffects$fade(int color) {
        float generated = ArcClouds.amount();
        return generated <= 0 ? color : (int) ((color >>> 24) * (1 - generated)) << 24 | color & 0xFFFFFF;
    }
}
