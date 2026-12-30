package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.client.ForcefieldShader;
import com.itmecasey.arceffects.client.WorldFxShader;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The game draws its clouds after translucent things, so they paint over any effect that lets light through, like a dome or
 * a pillar. While effects are on screen the clouds are drawn first instead, and the effects blend over them.
 */
@Mixin(LevelRenderer.class)
public class CloudOrderMixin {
    @Shadow
    @Final
    private LevelRenderState levelRenderState;
    @Unique
    private boolean arceffects$cloudsDrawn;

    @Shadow
    @Final
    private CloudRenderer cloudRenderer;

    @Inject(method = "executeClassicTransparency", at = @At("HEAD"))
    private void arceffects$cloudsFirst(ChunkSectionsToRender chunks, FeatureRenderDispatcher.PreparedFrame frame, RenderPass pass, CallbackInfo info) {
        arceffects$cloudsDrawn = false;
        CloudStatus status = net.minecraft.client.Minecraft.getInstance().options.getCloudStatus();
        if ((EffectManager.waitingToDraw() || ForcefieldShader.hasVisible() || WorldFxShader.hasVisible()) && status != CloudStatus.OFF && ARGB.alpha(levelRenderState.cloudColor) > 0) {
            cloudRenderer.render(status, pass);
            arceffects$cloudsDrawn = true;
        }
    }

    @Redirect(method = "executeClassicTransparency", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/CloudRenderer;render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
    private void arceffects$cloudsOnce(CloudRenderer renderer, CloudStatus status, RenderPass pass) {
        if (!arceffects$cloudsDrawn) {
            renderer.render(status, pass);
        }
    }
}
