package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.EffectManager;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The game draws its clouds in a pass of their own after the level, so they paint over any effect that lets light through,
 * like a dome or a pillar. When effects are on screen, that pass is run just before them instead, and they blend over it.
 */
@Mixin(LevelRenderer.class)
public class CloudOrderMixin {
    @ModifyArg(method = "addCloudsPass*", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/framegraph/FramePass;executes(Ljava/lang/Runnable;)V"))
    private Runnable arceffects$cloudsFirst(Runnable draw) {
        return EffectManager.cloudPass(draw);
    }
}
