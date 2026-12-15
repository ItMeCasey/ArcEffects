package com.itmecasey.arceffects.api;

import com.itmecasey.arceffects.net.ScreenPayload;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import net.minecraft.server.level.ServerPlayer;

/** Effects on one player's view. {@code amount} is in degrees for shake, recoil and fov kick, and 0 to 1 for a flash. */
public final class ScreenEffects {
    private ScreenEffects() {
    }

    public static void shake(ServerPlayer player, float degrees, int ticks) {
        BarelyCorePayloads.sendToPlayer(player, new ScreenPayload(ScreenPayload.SHAKE, degrees, ticks, 0));
    }

    public static void recoil(ServerPlayer player, float degrees, int ticks) {
        BarelyCorePayloads.sendToPlayer(player, new ScreenPayload(ScreenPayload.RECOIL, degrees, ticks, 0));
    }

    public static void fovKick(ServerPlayer player, float degrees, int ticks) {
        BarelyCorePayloads.sendToPlayer(player, new ScreenPayload(ScreenPayload.FOV, degrees, ticks, 0));
    }

    public static void flash(ServerPlayer player, int rgb, float amount, int ticks) {
        BarelyCorePayloads.sendToPlayer(player, new ScreenPayload(ScreenPayload.FLASH, amount, ticks, rgb));
    }
}
