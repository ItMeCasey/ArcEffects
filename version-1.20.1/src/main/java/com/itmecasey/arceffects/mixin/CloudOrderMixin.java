package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.CloudOrder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the game's clouds be drawn ahead of effects, and not a second time. */
@Mixin(LevelRenderer.class)
public abstract class CloudOrderMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void arceffects$frame(PoseStack pose, float partial, long nanos, boolean outline, Camera camera, GameRenderer renderer,
            LightTexture light, Matrix4f projection, CallbackInfo info) {
        Matrix4f m = pose.last().pose();
        CloudOrder.frame(m, projection);
        com.itmecasey.arceffects.client.EffectManager.prepareFrame(partial, m.m10(), m.m11(), m.m12());
    }

    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void arceffects$once(CallbackInfo info) {
        if (CloudOrder.skip()) {
            info.cancel();
        }
    }
}
