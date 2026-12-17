package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.CloudShader;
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

/** Generated clouds are drawn over the sky, before the world. */
@Mixin(LevelRenderer.class)
public abstract class SkyCloudsMixin {
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/LevelRenderer;renderSky(Lcom/mojang/blaze3d/vertex/PoseStack;Lorg/joml/Matrix4f;FLnet/minecraft/client/Camera;ZLjava/lang/Runnable;)V"))
    private void arceffects$clouds(PoseStack pose, float partial, long nanos, boolean outline, Camera camera, GameRenderer renderer,
            LightTexture light, Matrix4f projection, CallbackInfo info) {
        CloudShader.draw(new Matrix4f(pose.last().pose()), projection, camera);
    }
}
