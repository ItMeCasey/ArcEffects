package com.itmecasey.arceffects.forge;

import com.itmecasey.arceffects.client.ArcEffectsClient;
import com.itmecasey.arceffects.client.RenderTypes;
import com.itmecasey.arceffects.client.ScreenFx;
import com.mojang.brigadier.Command;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
// core-bypass: Core has no hooks for camera angles, FOV, a plain HUD layer or client commands
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.ViewportEvent;

/** Client-only hooks that Barely Core has no counterpart for. */
final class ForgeClient {
    private ForgeClient() {
    }

    static void install() {
        com.itmecasey.arceffects.client.DissolveRender.setBlockTesselator((renderer, out, level, pos, state, model, seed) ->
                renderer.tesselateBlock(out, 0f, 0f, 0f, level, pos, state, model, seed,
                        net.minecraftforge.client.model.data.ModelData.EMPTY));
        com.itmecasey.arceffects.client.EffectManager.useShaders();
        com.itmecasey.arceffects.client.CloudShader.enable();
        RenderTypes.register();
        ArcEffectsClient.init();
        ViewportEvent.ComputeCameraAngles.BUS.addListener((ViewportEvent.ComputeCameraAngles event) -> {
            float[] extra = ScreenFx.angles();
            event.setYaw(event.getYaw() + extra[0]);
            event.setPitch(event.getPitch() + extra[1]);
            event.setRoll(event.getRoll() + extra[2]);
        });
        ViewportEvent.ComputeFov.BUS.addListener((ViewportEvent.ComputeFov event) -> event.setFOV(event.getFOV() + ScreenFx.fov()));
        AddGuiOverlayLayersEvent.BUS.addListener((AddGuiOverlayLayersEvent event) -> event.getLayeredDraw()
                .add(Identifier.fromNamespaceAndPath("arceffects", "screen"), (graphics, delta) -> ScreenFx.draw(graphics)));
        RegisterClientCommandsEvent.BUS.addListener((RegisterClientCommandsEvent event) -> ArcEffectsClient.commands(
                (name, action) -> event.getDispatcher().register(Commands.literal(name[0]).then(Commands.literal(name[1]).executes(context -> {
                    action.run();
                    return Command.SINGLE_SUCCESS;
                })))));
    }
}
