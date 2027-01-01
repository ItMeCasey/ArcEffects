package com.itmecasey.arceffects.neoforge;

import com.itmecasey.arceffects.ArcEffectsMod;
import com.itmecasey.arceffects.client.ArcClouds;
import com.itmecasey.arceffects.client.ArcParticles;
import com.itmecasey.arceffects.core.Clouds;
import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.client.RenderTypes;
import com.itmecasey.arceffects.client.ScreenFx;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
// core-bypass: Core has no hooks for level geometry, render pipelines, camera angles or FOV
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Client-only hooks that Barely Core has no counterpart for. */
@EventBusSubscriber(modid = ArcEffectsMod.MODID, value = Dist.CLIENT)
public final class NeoForgeClient {
    static {
        com.itmecasey.arceffects.client.DissolveRender.setBlockTesselator((renderer, out, level, pos, state, model, seed) ->
                renderer.tesselateBlock(out, 0f, 0f, 0f, level, pos, state, model, seed));
    }

    private NeoForgeClient() {
    }

    @SubscribeEvent
    public static void pipelines(RegisterRenderPipelinesEvent event) {
        EffectManager.useShaders();
        com.itmecasey.arceffects.client.CloudShader.enable();
        event.registerPipeline(RenderTypes.GLOW_PIPELINE);
        event.registerPipeline(RenderTypes.SHADE_PIPELINE);
        event.registerPipeline(RenderTypes.OCCLUDER_PIPELINE);
        event.registerPipeline(RenderTypes.SKY_PIPELINE);
        event.registerPipeline(RenderTypes.SOFT_GLOW_PIPELINE);
        event.registerPipeline(RenderTypes.SOFT_SHADE_PIPELINE);
        event.registerPipeline(RenderTypes.SOFT_SKY_PIPELINE);
        event.registerPipeline(com.itmecasey.arceffects.client.CloudShader.PIPELINE);
        event.registerPipeline(com.itmecasey.arceffects.client.CloudShader.BAKE_PIPELINE);
        event.registerPipeline(com.itmecasey.arceffects.client.CloudShader.VIEW_PIPELINE);
        event.registerPipeline(RenderTypes.SOFT_OCCLUDER_PIPELINE);
        event.registerPipeline(RenderTypes.PACK_GLOW_PIPELINE);
        event.registerPipeline(RenderTypes.PACK_SHADE_PIPELINE);
        event.registerPipeline(RenderTypes.PACK_SKY_PIPELINE);
    }

    @SubscribeEvent
    public static void geometry(SubmitCustomGeometryEvent event) {
        EffectManager.submit(event.getPoseStack(), event.getSubmitNodeCollector(), event.getLevelRenderState().cameraRenderState.pos, event.getLevelRenderState().cameraRenderState.viewRotationMatrix,
                Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles event) {
        float[] extra = ScreenFx.angles();
        event.setYaw(event.getYaw() + extra[0]);
        event.setPitch(event.getPitch() + extra[1]);
        event.setRoll(event.getRoll() + extra[2]);
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov event) {
        event.setFOV(event.getFOV() + ScreenFx.fov());
    }

    @SubscribeEvent
    public static void particles(ClientTickEvent.Post event) {
        ArcParticles.tick(Minecraft.getInstance());
    }

    /** {@code /arcparticles on} and {@code off}: swaps vanilla's particles for Arc Effects' on this client. */
    @SubscribeEvent
    public static void commands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("arcparticles")
                .then(Commands.literal("on").executes(context -> particles(true)))
                .then(Commands.literal("off").executes(context -> particles(false))));
    }

    /** {@code /arcclouds fluffy} (or another style) swaps in generated clouds; {@code /arcclouds off} swaps back. */
    @SubscribeEvent
    public static void cloudCommands(RegisterClientCommandsEvent event) {
        var root = Commands.literal("arcclouds").then(Commands.literal("off").executes(context -> {
            ArcClouds.off();
            return 1;
        }));
        Clouds.PRESETS.forEach((name, style) -> root.then(Commands.literal(name).executes(context -> {
            ArcClouds.set(style);
            return 1;
        })));
        event.getDispatcher().register(root);
    }

    private static int particles(boolean on) {
        ArcParticles.setEnabled(on);
        return 1;
    }

    @SubscribeEvent
    public static void afterLevel(net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterLevel event) {
        EffectManager.drawAfterPack(event.getModelViewMatrix());
        com.itmecasey.arceffects.client.GodRaysShader.draw(event.getModelViewMatrix(), event.getLevelRenderState().cameraRenderState.projectionMatrix);
    }

    @SubscribeEvent
    public static void afterTranslucents(net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterTranslucentFeatures event) {
        EffectManager.drawInLevel();
    }

    @SubscribeEvent
    public static void sky(net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterSky event) {
        com.itmecasey.arceffects.client.CloudShader.draw(event.getModelViewMatrix(), event.getLevelRenderState().cameraRenderState.pos);
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event) {
        float storm = com.itmecasey.arceffects.client.CloudShader.fogStorm();
        if (storm > 0 && Minecraft.getInstance().level != null && Minecraft.getInstance().level.dimensionType().hasSkyLight()) {
            event.setRed(event.getRed() + (0.215F - event.getRed()) * storm);
            event.setGreen(event.getGreen() + (0.235F - event.getGreen()) * storm);
            event.setBlue(event.getBlue() + (0.245F - event.getBlue()) * storm);
        }
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post event) {
        ScreenFx.draw(event.getGuiGraphics());
    }
}
