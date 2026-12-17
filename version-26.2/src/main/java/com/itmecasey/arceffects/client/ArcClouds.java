package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.core.Canvas;
import com.itmecasey.arceffects.core.Clouds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * Replaces the game's clouds with generated ones. Off until something turns it on: a mod with {@link #set}, or a player with
 * {@code /arcclouds <style>}. They darken by themselves when it rains and again in a thunderstorm.
 */
public final class ArcClouds {
    private static Clouds.Style style;
    private static long nanos, frames;
    private static boolean serverPicked;

    /** A style the server asked for by name, or "off". */
    public static void fromServer(String name) {
        style = com.itmecasey.arceffects.core.Clouds.PRESETS.get(name);
        serverPicked = style != null;
    }

    /** Clouds a server turned on do not follow the player out of it. */
    static void tick(Minecraft minecraft) {
        if (serverPicked && minecraft.level == null) {
            serverPicked = false;
            style = null;
        }
    }

    private ArcClouds() {
    }

    static Clouds.Style style() {
        return style;
    }

    public static boolean enabled() {
        return style != null;
    }

    /** Draws clouds in this style instead of vanilla's. Start from one of {@link Clouds#PRESETS} or build your own. */
    public static void set(Clouds.Style value) {
        style = value;
    }

    /** Gives the sky back to vanilla. */
    public static void off() {
        style = null;
    }

    /** Average milliseconds spent building the clouds per frame since the last call, for measuring. */
    public static double takeAverageMillis() {
        double out = frames == 0 ? 0 : nanos / 1e6 / frames;
        nanos = frames = 0;
        return out;
    }

    static void draw(Canvas canvas, ClientLevel level, float partialTick) {
        Clouds.Style now = style;
        if (CloudShader.enabled() || now == null || !level.dimensionType().hasSkyLight()) {
            return;
        }
        double day = (level.getOverworldClockTime() % 24000 + partialTick) / 24000.0;
        double daylight = Math.max(0, Math.min(1, 0.5 + 1.6 * Math.sin(day * 2 * Math.PI)));
        double range = Math.min(560, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 * 1.6);
        long began = System.nanoTime();
        Clouds.draw(canvas, now, level.getGameTime() + partialTick, level.getRainLevel(partialTick), level.getThunderLevel(partialTick), daylight, range);
        nanos += System.nanoTime() - began;
        frames++;
    }
}
