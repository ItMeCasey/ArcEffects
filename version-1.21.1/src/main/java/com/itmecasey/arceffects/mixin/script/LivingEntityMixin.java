package com.itmecasey.arceffects.mixin.script;

import com.itmecasey.arceffects.server.script.Triggers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The hit_entity and kill triggers. */
// core-bypass: Barely Core has no event for this yet (it has commands, join, start, stop and tick), so this hooks vanilla on every loader
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow
    protected boolean dead;

    @Inject(method = "hurt", at = @At("RETURN"))
    private void arceffects$hurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> info) {
        if (info.getReturnValue() && ((LivingEntity) (Object) this).level() instanceof ServerLevel level) {
            Triggers.hurt(level, (LivingEntity) (Object) this, source);
        }
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void arceffects$die(DamageSource source, CallbackInfo info) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!dead && !self.isRemoved()) {
            Triggers.death(self, source);
        }
    }
}
