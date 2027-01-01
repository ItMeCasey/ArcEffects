package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.DissolveRender;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skips fully dissolved entities and scales ground shadows during active dissolve/materialize sweeps. */
@Mixin(EntityRenderDispatcher.class)
public class EntityDissolveMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void arceffects$hideDissolved(E entity, Frustum frustum, double x, double y, double z,
                                                             float partialTick, CallbackInfoReturnable<Boolean> cir) {
        if (DissolveRender.isEntityFullyHidden(entity.getId())) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "extractEntity", at = @At("RETURN"))
    private <E extends Entity> void arceffects$scaleShadow(E entity, float partialTick,
                                                           CallbackInfoReturnable<EntityRenderState> cir) {
        if (DissolveRender.hasActiveModelSlices()) {
            EntityRenderState state = cir.getReturnValue();
            if (state != null) {
                state.shadowRadius *= DissolveRender.entityShadowScale(entity.getId());
            }
        }
    }
}
