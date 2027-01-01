package com.itmecasey.arceffects.mixin;

import com.itmecasey.arceffects.client.DissolveRender;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Slices entity and block-entity model parts along active dissolve/materialize scan planes. */
@Mixin(ModelPart.class)
public class ModelPartDissolveMixin {
    @ModifyVariable(method = "compile", at = @At("HEAD"), argsOnly = true)
    private VertexConsumer arceffects$sliceModelPart(VertexConsumer consumer, PoseStack.Pose pose) {
        return DissolveRender.hasActiveModelSlices() ? DissolveRender.wrapPoseConsumer(pose, consumer) : consumer;
    }
}
