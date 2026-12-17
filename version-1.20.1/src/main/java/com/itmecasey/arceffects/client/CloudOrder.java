package com.itmecasey.arceffects.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The game draws its clouds after translucent things, so they paint over any effect that lets light through, like a dome or
 * a pillar. When effects are about to be drawn the clouds are drawn first instead, once, and the effects blend over them.
 * With Fabulous graphics or a shader pack the clouds are left where they are.
 */
public final class CloudOrder {
    private static final Matrix4f view = new Matrix4f(), projection = new Matrix4f();
    private static boolean inLevel, drawn, early, drawing;

    private CloudOrder() {
    }

    /** A new frame of the level is starting, seen this way. */
    public static void frame(Matrix4f viewRotation, Matrix4f levelProjection) {
        view.set(viewRotation);
        projection.set(levelProjection);
        inLevel = true;
        drawn = early = false;
    }

    /** Asked as the game is about to draw its clouds: true if they have already been drawn this frame. */
    public static boolean skip() {
        if (drawing) {
            return false;
        }
        drawn = true;
        return early;
    }

    static void first(Vec3 camera, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!inLevel || drawn || early || ShaderPacks.active() || Minecraft.useShaderTransparency()
                || minecraft.options.getCloudsType() == CloudStatus.OFF) {
            return;
        }
        early = drawing = true;
        try {
            PoseStack pose = new PoseStack();
            pose.mulPoseMatrix(view);
            minecraft.levelRenderer.renderClouds(pose, projection, partialTick, camera.x, camera.y, camera.z);
        } finally {
            drawing = false;
        }
    }
}
