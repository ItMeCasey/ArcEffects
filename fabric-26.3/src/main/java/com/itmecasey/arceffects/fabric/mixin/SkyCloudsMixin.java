package com.itmecasey.arceffects.fabric.mixin;

import com.itmecasey.arceffects.client.CloudShader;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Generated clouds are drawn over the sky, before the world. */
@Mixin(SkyRenderer.class)
public class SkyCloudsMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void arceffects$clouds(GpuBufferSlice fog, SkyRenderState state, CallbackInfo info) {
        var camera = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        CloudShader.draw(camera.viewRotationMatrix, camera.pos);
    }
}
