package com.itmecasey.arceffects.fabric.mixin;

import com.itmecasey.arceffects.client.EffectManager;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws shader effects with the level's other translucent features. */
@Mixin(LevelRenderer.class)
public class EffectPassMixin {
    @Inject(method = "executeClassicTransparency", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executeTranslucent(Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
    private void arceffects$effects(ChunkSectionsToRender chunks, ChunkSectionsToRender.ImprovedFogTextures fog, FeatureRenderDispatcher.PreparedFrame frame, RenderPass pass, boolean waterMask, CallbackInfo info) {
        EffectManager.drawInLevel(pass);
    }
}
