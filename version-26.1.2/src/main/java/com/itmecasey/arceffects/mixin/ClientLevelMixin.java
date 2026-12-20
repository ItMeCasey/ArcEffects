package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.ArcParticles;
import com.itmecasey.arceffects.client.Glow;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block break fragments are built directly, so they need their own hook. */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
    private void arceffects$replace(BlockPos pos, BlockState state, CallbackInfo info) {
        if (ArcParticles.takeBreak((ClientLevel) (Object) this, pos, state)) {
            info.cancel();
        }
    }

    @Inject(method = "setBlocksDirty", at = @At("TAIL"))
    private void arceffects$glowDirty(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo info) {
        Glow.invalidate();
    }
}
