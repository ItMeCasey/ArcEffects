package com.itmecasey.arceffects.server.script;

import com.itmecasey.arceffects.core.Clouds;
import com.itmecasey.arceffects.net.CloudsPayload;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Generated clouds that the server has asked players' clients to show. */
public final class ScriptClouds {
    /** The style everybody gets, including players who join later, or null if the server has not picked one. */
    private static String everyone;
    private static double everyoneHeight = Double.NaN;

    private ScriptClouds() {
    }

    private static String check(String style) {
        if (style == null || (!style.equals("off") && !Clouds.PRESETS.containsKey(style))) {
            throw new IllegalArgumentException("No cloud style called " + style + "; there are " + Clouds.PRESETS.keySet() + " and off");
        }
        return style;
    }

    public static void send(ServerPlayer player, String style) {
        send(player, style, Double.NaN);
    }

    public static void send(ServerPlayer player, String style, double height) {
        BarelyCorePayloads.sendToPlayer(player, new CloudsPayload(check(style), height));
    }

    public static void all(MinecraftServer server, String style) {
        all(server, style, Double.NaN);
    }

    public static void all(MinecraftServer server, String style, double height) {
        everyone = check(style).equals("off") ? null : style;
        everyoneHeight = everyone == null ? Double.NaN : height;
        BarelyCorePayloads.sendToAll(server, new CloudsPayload(style, height));
    }

    static void joined(ServerPlayer player) {
        if (everyone != null) {
            send(player, everyone, everyoneHeight);
        }
    }

    static void reset() {
        everyone = null;
        everyoneHeight = Double.NaN;
    }
}
