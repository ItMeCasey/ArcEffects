package com.itmecasey.arceffects.fabric;

import com.itmecasey.arceffects.client.ArcEffectsClient;
import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.client.RenderTypes;
import com.itmecasey.arceffects.client.ScreenFx;
import com.mojang.brigadier.Command;
import net.fabricmc.api.ClientModInitializer;
// core-bypass: Core has no hooks for level geometry, a plain HUD layer or client commands
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;

/** Fabric client entry: the hooks Barely Core has no counterpart for. */
public final class FabricArcEffectsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        com.itmecasey.arceffects.client.DissolveRender.setBlockTesselator((state, pos, level, ps, vc, random) ->
                Minecraft.getInstance().getBlockRenderer().renderBatched(state, pos, level, ps, vc, false, random));
        RenderTypes.register();
        ArcEffectsClient.init();
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> EffectManager.submit(context.matrixStack(),
                Minecraft.getInstance().renderBuffers().bufferSource(), context.camera().getPosition(),
                context.tickCounter().getGameTimeDeltaPartialTick(false)));
        HudRenderCallback.EVENT.register((graphics, delta) -> ScreenFx.draw(graphics));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> ArcEffectsClient.commands(
                (name, action) -> dispatcher.register(ClientCommandManager.literal(name[0]).then(ClientCommandManager.literal(name[1]).executes(context -> {
                    action.run();
                    return Command.SINGLE_SUCCESS;
                })))));
    }
}
