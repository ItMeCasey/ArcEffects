package com.itmecasey.arceffects.fabric.mixin;

import com.itmecasey.arceffects.client.ScreenFx;
import net.minecraft.client.Camera;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Camera shake, recoil and the FOV kick; Fabric has no events for them. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;
    @Shadow
    @Final
    private Quaternionf rotation;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
    private void arceffects$angles(CallbackInfo info) {
        float[] extra = ScreenFx.angles();
        if (extra[0] != 0 || extra[1] != 0 || extra[2] != 0) {
            setRotation(yRot + extra[0], xRot + extra[1]);
            rotation.rotateZ((float) -Math.toRadians(extra[2]));
        }
    }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void arceffects$fov(float partialTicks, CallbackInfoReturnable<Float> info) {
        info.setReturnValue(info.getReturnValueF() + ScreenFx.fov());
    }
}
