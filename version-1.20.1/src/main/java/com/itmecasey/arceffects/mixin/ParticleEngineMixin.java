package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.ArcParticles;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every vanilla particle made from a particle type comes through here. */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void arceffects$replace(ParticleOptions options, double x, double y, double z, double xa, double ya, double za,
                                    CallbackInfoReturnable<Particle> info) {
        if (ArcParticles.take(options, x, y, z, xa, ya, za)) {
            info.setReturnValue(null);
        }
    }
}
