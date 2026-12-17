package com.itmecasey.arceffects.fabric.mixin;

import com.itmecasey.arceffects.client.CloudShader;
import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Generated clouds are drawn over the sky, just before the first of the world. */
@Mixin(ChunkSectionsToRender.class)
public class SkyCloudsMixin {
    @Inject(method = "renderGroup", at = @At("HEAD"))
    private void arceffects$clouds(ChunkSectionLayerGroup group, GpuSampler sampler, CallbackInfo info) {
        if (group != ChunkSectionLayerGroup.OPAQUE) {
            return;
        }
        var camera = Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
        if (camera.fogType == FogType.LAVA || camera.fogType == FogType.POWDER_SNOW || camera.entityRenderState.doesMobEffectBlockSky) {
            return;
        }
        CloudShader.draw(camera.viewRotationMatrix, camera.pos);
    }
}
