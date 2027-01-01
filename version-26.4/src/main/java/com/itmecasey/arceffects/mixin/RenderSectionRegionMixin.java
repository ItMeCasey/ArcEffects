package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.DissolveRender;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hides a dissolving or materializing block from the static chunk mesh while {@link DissolveRender} draws its sliced mesh. */
@Mixin(RenderSectionRegion.class)
public class RenderSectionRegionMixin {
    @Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true)
    private void arceffects$hideDissolving(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        if (DissolveRender.isBlockHidden(pos)) {
            cir.setReturnValue(Blocks.AIR.defaultBlockState());
        }
    }
}
