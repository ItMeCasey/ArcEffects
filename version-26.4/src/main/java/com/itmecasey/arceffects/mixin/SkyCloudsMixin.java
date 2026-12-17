package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.CloudShader;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Generated clouds are drawn over the sky, in the sky's own pass. NeoForge's after-sky event only fires with improved
 * fog on, so every loader uses this.
 */
@Mixin(SkyRenderer.class)
public class SkyCloudsMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void arceffects$clouds(SkyRenderState state, RenderPass pass, Vector4f fogColor, CallbackInfo info) {
        var camera = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        CloudShader.draw(pass, camera.viewRotationMatrix, camera.pos);
    }
}
