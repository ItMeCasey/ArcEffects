package com.itmecasey.arceffects.mixin.script;

import com.itmecasey.arceffects.server.script.Triggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The kill trigger when the one killed is a player: players have their own die, which does not go through LivingEntity's. */
// core-bypass: Barely Core has no event for this yet (it has commands, join, start, stop and tick), so this hooks vanilla on every loader
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "die", at = @At("HEAD"))
    private void arceffects$die(DamageSource source, CallbackInfo info) {
        Triggers.death((ServerPlayer) (Object) this, source);
    }
}
