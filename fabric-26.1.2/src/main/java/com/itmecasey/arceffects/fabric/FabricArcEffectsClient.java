package com.itmecasey.arceffects.fabric;

import com.itmecasey.arceffects.client.ArcEffectsClient;
import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.client.RenderTypes;
import com.itmecasey.arceffects.client.ScreenFx;
import com.mojang.brigadier.Command;
import net.fabricmc.api.ClientModInitializer;
// core-bypass: Core has no hooks for level geometry, a plain HUD layer or client commands
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Fabric client entry: the hooks Barely Core has no counterpart for. */
public final class FabricArcEffectsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        com.itmecasey.arceffects.client.DissolveRender.setBlockTesselator((renderer, out, level, pos, state, model, seed) ->
                renderer.tesselateBlock(out, 0f, 0f, 0f, level, pos, state, model, seed));
        EffectManager.useShaders();
        com.itmecasey.arceffects.client.CloudShader.enable();
        RenderTypes.register();
        ArcEffectsClient.init();
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> EffectManager.submit(context.poseStack(), context.submitNodeCollector(),
                context.levelState().cameraRenderState.pos, context.levelState().cameraRenderState.viewRotationMatrix, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false)));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("arceffects", "screen"), (graphics, delta) -> ScreenFx.draw(graphics));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> ArcEffectsClient.commands(
                (name, action) -> dispatcher.register(ClientCommands.literal(name[0]).then(ClientCommands.literal(name[1]).executes(context -> {
                    action.run();
                    return Command.SINGLE_SUCCESS;
                })))));
    }
}
