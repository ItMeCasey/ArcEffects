package com.itmecasey.arceffects.mixin.script;

import com.itmecasey.arceffects.server.script.Triggers;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The projectile_impact trigger. */
// core-bypass: Barely Core has no event for this yet (it has commands, join, start, stop and tick), so this hooks vanilla on every loader
@Mixin(Projectile.class)
public abstract class ProjectileMixin {
    @Inject(method = "onHit", at = @At("HEAD"))
    private void arceffects$hit(HitResult hit, CallbackInfo info) {
        Triggers.impact((Projectile) (Object) this, hit);
    }
}
