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
    private NeoForgeClient() {
    }

    @SubscribeEvent
    public static void pipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(RenderTypes.GLOW_PIPELINE);
        event.registerPipeline(RenderTypes.SHADE_PIPELINE);
        event.registerPipeline(RenderTypes.OCCLUDER_PIPELINE);
        event.registerPipeline(RenderTypes.SKY_PIPELINE);
    }

    @SubscribeEvent
    public static void geometry(SubmitCustomGeometryEvent event) {
        EffectManager.submit(event.getPoseStack(), event.getSubmitNodeCollector(), event.getLevelRenderState().cameraRenderState.pos,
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
    public static void hud(RenderGuiEvent.Post event) {
        ScreenFx.draw(event.getGuiGraphics());
    }
}
