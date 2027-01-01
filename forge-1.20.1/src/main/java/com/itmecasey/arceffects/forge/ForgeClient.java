package com.itmecasey.arceffects.forge;

import com.itmecasey.arceffects.client.ArcEffectsClient;
import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.client.ScreenFx;
import com.mojang.brigadier.Command;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
// core-bypass: Core has no hooks for level geometry, camera angles, FOV, a plain HUD layer or client commands
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;

/** Client-only hooks that Barely Core has no counterpart for. */
final class ForgeClient {
    private ForgeClient() {
    }

    static void install() {
        com.itmecasey.arceffects.client.DissolveRender.setBlockTesselator((state, pos, level, ps, vc, random) ->
                Minecraft.getInstance().getBlockRenderer().renderBatched(state, pos, level, ps, vc, false, random,
                        net.minecraftforge.client.model.data.ModelData.EMPTY, null));
        ArcEffectsClient.init();
        MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
                // on this version the camera's rotation is in the event's pose stack
                EffectManager.submit(event.getPoseStack(), Minecraft.getInstance().renderBuffers().bufferSource(), event.getCamera().getPosition(),
                        event.getPartialTick());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ViewportEvent.ComputeCameraAngles event) -> {
            float[] extra = ScreenFx.angles();
            event.setYaw(event.getYaw() + extra[0]);
            event.setPitch(event.getPitch() + extra[1]);
            event.setRoll(event.getRoll() + extra[2]);
        });
        MinecraftForge.EVENT_BUS.addListener((ViewportEvent.ComputeFov event) -> event.setFOV(event.getFOV() + ScreenFx.fov()));
        // fires once a frame while the HUD draws
        MinecraftForge.EVENT_BUS.addListener((CustomizeGuiOverlayEvent.Chat event) -> ScreenFx.draw(event.getGuiGraphics()));
        MinecraftForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) -> ArcEffectsClient.commands(
                (name, action) -> event.getDispatcher().register(Commands.literal(name[0]).then(Commands.literal(name[1]).executes(context -> {
                    action.run();
                    return Command.SINGLE_SUCCESS;
                })))));
    }
}
