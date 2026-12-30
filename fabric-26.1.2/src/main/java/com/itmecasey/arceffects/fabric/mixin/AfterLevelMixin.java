package com.itmecasey.arceffects.fabric.mixin;

import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.client.GodRaysShader;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With a shader pack on, effects are drawn once the pack has finished with the level. */
@Mixin(GameRenderer.class)
public class AfterLevelMixin {
    @Shadow
    @Final
    private GameRenderState gameRenderState;

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lorg/joml/Matrix4fc;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;ZLnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;)V"))
    private void arceffects$afterLevel(CallbackInfo info) {
        EffectManager.drawAfterPack(null);
        var cam = gameRenderState.levelRenderState.cameraRenderState;
        GodRaysShader.draw(cam.viewRotationMatrix, cam.projectionMatrix);
    }
}
