package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.DissolveRender;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skips or slices block entities whose block is actively dissolving or materializing. */
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityDissolveMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity> void arceffects$hideDissolved(E blockEntity, float partialTick, PoseStack poseStack,
                                                                  MultiBufferSource bufferSource, CallbackInfo ci) {
        if (DissolveRender.isBlockFullyHidden(blockEntity.getBlockPos())) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
    private <E extends BlockEntity> MultiBufferSource arceffects$sliceBlockEntity(MultiBufferSource bufferSource, E blockEntity) {
        return DissolveRender.wrapBlockEntityBuffers(blockEntity.getBlockPos(), bufferSource);
    }
}
