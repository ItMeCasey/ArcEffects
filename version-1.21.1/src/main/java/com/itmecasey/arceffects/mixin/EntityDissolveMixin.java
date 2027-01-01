package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.DissolveRender;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skips fully dissolved entities and slices partially dissolved entities along the active scan plane. */
@Mixin(EntityRenderDispatcher.class)
public class EntityDissolveMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void arceffects$hideDissolved(E entity, Frustum frustum, double x, double y, double z,
                                                             CallbackInfoReturnable<Boolean> cir) {
        if (DissolveRender.isEntityFullyHidden(entity.getId())) {
            cir.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
    private <E extends Entity> MultiBufferSource arceffects$sliceEntity(MultiBufferSource buffer, E entity) {
        return DissolveRender.wrapEntityBuffers(entity.getId(), buffer);
    }
}
