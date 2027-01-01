package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.DissolveRender;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skips block entities whose block has dissolved past the bottom scan plane. */
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityDissolveMixin {
    @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
    private <S extends BlockEntityRenderState> void arceffects$hideDissolved(
            S state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        if (DissolveRender.isBlockFullyHidden(state.blockPos)) {
            ci.cancel();
        }
    }
}
