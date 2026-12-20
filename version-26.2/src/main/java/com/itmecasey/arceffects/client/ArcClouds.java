package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.core.Canvas;
import com.itmecasey.arceffects.core.CloudFade;
import com.itmecasey.arceffects.core.Clouds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * Replaces the game's clouds with generated ones. Off until something turns it on: a mod with {@link #set}, or a player with
 * {@code /arcclouds <style>}. They darken by themselves when it rains and again in a thunderstorm.
 */
public final class ArcClouds {
    private static final CloudFade FADE = new CloudFade();
    private static long nanos, frames, fadedAt;
    private static ClientLevel world;
    /** Ticks left in which a style from the server is how the world already looks, not a change to ease into. */
    private static int arriving;
    private static boolean serverPicked;
    private static Double heightOverride;

    /** Overrides the altitude (Y-level) of generated clouds, or null to use each style's default. */
    public static void setHeight(Double height) {
        heightOverride = height;
    }

    public static Double heightOverride() {
        return heightOverride;
    }

    /** A style the server asked for by name, or "off". */
    public static void fromServer(String name) {
        fromServer(name, Double.NaN);
    }

    /** A style the server asked for by name, or "off", with an optional altitude override (NaN for default). */
    public static void fromServer(String name, double height) {
        Clouds.Style value = Clouds.PRESETS.get(name);
        if (value != null && !Double.isNaN(height)) {
            value = value.height(height);
        } else if (value != null && heightOverride != null) {
            value = value.height(heightOverride);
        }
        if (arriving > 0 || Minecraft.getInstance().level != world) {
            FADE.snap(value);
        } else {
            change(value);
        }
        serverPicked = value != null;
    }

    private static void change(Clouds.Style value) {
        if (Minecraft.getInstance().level == null) {
            FADE.snap(value);
            return;
        }
        if (!FADE.fading()) {
            fadedAt = System.nanoTime();
        }
        FADE.set(value);
    }

    /** Clouds a server turned on do not follow the player out of it. */
    static void tick(Minecraft minecraft) {
        if (minecraft.level != world) {
            world = minecraft.level;
            arriving = 40;
            if (serverPicked && world == null) {
                serverPicked = false;
                FADE.snap(null);
            } else {
                FADE.snap(FADE.target());
            }
        } else if (arriving > 0 && minecraft.player != null) {
            arriving--;
        }
    }

    private ArcClouds() {
    }

    /** The style to draw right now, part way between two while they change, or null with nothing to draw. */
    static Clouds.Style style() {
        if (FADE.fading()) {
            long now = System.nanoTime();
            if (!Minecraft.getInstance().isPaused()) {
                FADE.advance(Math.min(0.1, (now - fadedAt) / 1e9));
            }
            fadedAt = now;
        }
        Clouds.Style current = FADE.current();
        if (current != null && heightOverride != null) {
            return current.height(heightOverride);
        }
        return current;
    }

    static CloudFade fade() {
        return FADE;
    }

    /** How much of the generated clouds is there, 0 to 1: in between while they ease in or out. */
    public static float amount() {
        style();
        return (float) FADE.amount();
    }

    /** Whether generated clouds are what was asked for. They may still be easing in or out. */
    public static boolean enabled() {
        return FADE.target() != null;
    }

    /** Whether any generated clouds are on screen, including ones on their way out. */
    static boolean showing() {
        return style() != null;
    }

    /** Draws clouds in this style instead of vanilla's. Start from one of {@link Clouds#PRESETS} or build your own. */
    public static void set(Clouds.Style value) {
        change(value);
    }

    /** Gives the sky back to vanilla. */
    public static void off() {
        change(null);
    }

    /** Average milliseconds spent building the clouds per frame since the last call, for measuring. */
    public static double takeAverageMillis() {
        double out = frames == 0 ? 0 : nanos / 1e6 / frames;
        nanos = frames = 0;
        return out;
    }

    static void draw(Canvas canvas, ClientLevel level, float partialTick) {
        Clouds.Style now = style();
        if (CloudShader.enabled() || now == null || !level.dimensionType().hasSkyLight()) {
            return;
        }
        double day = (level.getOverworldClockTime() % 24000 + partialTick) / 24000.0;
        double daylight = Math.max(0, Math.min(1, 0.5 + 1.6 * Math.sin(day * 2 * Math.PI)));
        double range = Math.min(560, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 * 1.6);
        long began = System.nanoTime();
        double ticks = level.getGameTime() + partialTick;
        FADE.follow(ticks, canvas.camera().x(), canvas.camera().z());
        Clouds.draw(canvas, now, ticks, FADE.time(ticks), FADE.drift(ticks), FADE.amount(), level.getRainLevel(partialTick), level.getThunderLevel(partialTick), daylight, range);
        nanos += System.nanoTime() - began;
        frames++;
    }
}
