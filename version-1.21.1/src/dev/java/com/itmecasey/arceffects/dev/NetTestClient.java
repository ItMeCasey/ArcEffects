package com.itmecasey.arceffects.dev;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.client.ArcClouds;
import com.itmecasey.arceffects.client.ArcParticles;
import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.client.ItemFlights;
import com.itmecasey.arceffects.client.ScreenFx;
import com.itmecasey.arceffects.core.Catalog;
import com.itmecasey.arceffects.core.Motes;
import com.itmecasey.arceffects.core.Spec;
import com.itmecasey.arceffects.core.Tune;
import com.itmecasey.arceffects.net.PlayPayload;
import com.itmecasey.arceffects.net.ScreenPayload;
import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development only: the client half of {@code scripts/server_test.py}. Joins the dedicated test server, asks it to play
 * things through the public API, and checks what actually arrived. Prints {@code NETTEST PASS} or {@code NETTEST FAIL} lines.
 */
public final class NetTestClient {
    private static final Logger LOGGER = LoggerFactory.getLogger("ArcEffects");

    private record Step(int delay, Runnable action) {
    }

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static final List<String> SOUNDS = new ArrayList<>();
    private static boolean connecting, planned;
    private static int idle, wait, failures;
    private static float fovBefore;

    private NetTestClient() {
    }

    public static void install() {
        BarelyCoreClient.tick(minecraft -> tick());
    }

    private static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.mouseHandler.isMouseGrabbed()) {
            minecraft.mouseHandler.releaseMouse();
        }
        if (!connecting) {
            if (minecraft.getOverlay() == null && minecraft.screen != null && minecraft.level == null && ++idle > 40) {
                connecting = true;
                idle = 0;
                minecraft.options.pauseOnLostFocus = false;
                String address = System.getenv("ARCEFFECTS_NETTEST");
                ConnectScreen.startConnecting(new TitleScreen(), minecraft, ServerAddress.parseString(address),
                        new ServerData("Arc Effects test", address, ServerData.Type.OTHER), false, null);
            }
        } else if (!planned) {
            if (minecraft.level != null && minecraft.player != null && minecraft.screen == null && ++idle > 120) {
                planned = true;
                minecraft.getSoundManager().addListener((sound, event, range) -> SOUNDS.add(sound.getLocation().toString()));
                plan();
            }
        } else if (wait > 0) {
            wait--;
        } else {
            Step step = STEPS.poll();
            if (step != null) {
                try {
                    step.action().run();
                } catch (RuntimeException e) {
                    LOGGER.error("NETTEST FAIL exception in a step", e);
                    failures++;
                }
                wait = STEPS.isEmpty() ? 0 : STEPS.peek().delay();
            }
        }
    }

    private static void plan() {
        // ---- effects that already exist when a player arrives
        check(1, "a player who joins later sees an effect that was already running", () -> has(p -> p.spec().effect().equals("flame")));
        clear();

        // ---- one-shot, and its sound, from close enough to hear it
        command(1, "tp @s 0.5 -60 0.5");
        ask("laser");
        check(10, "a beam played on the server arrives", () -> has(p -> p.spec().style().equals("laser") && p.spec().life() == 20));
        check(1, "its sound plays", () -> "laser".equals(lastSound()));
        check(40, "it goes away when its life is over", () -> active().isEmpty());

        // ---- every preset survives the trip
        ask("presets");
        check(30, "all " + Catalog.presets().size() + " presets arrive", () -> active().size() == Catalog.presets().size());
        clear();

        // ---- every field survives the trip
        ask("fields");
        check(10, "beam settings arrive unchanged", () -> has(p -> {
            Spec s = p.spec();
            return s.path().equals("helix") && s.style().equals("plasma") && s.color() == 0x123456 && s.width() == 1.5f
                    && s.radius() == 3.25f && s.intensity() == 0.75f && s.speed() == 2 && s.count() == 5 && s.life() == 400
                    && s.light() == 7 && s.has(Spec.SPARKS) && s.sound().isEmpty()
                    && s.tune().equals(new Tune(0x111111, 0x222222, 0x333333, 0x444444, 0x555555, 0x666666, 1.75f, 0.5f, 0.625f));
        }));
        check(1, "hand anchors arrive unchanged", () -> has(p -> {
            Anchor a = p.anchors().get(0);
            return a.kind() == Anchor.Kind.HAND && !a.mainHand() && a.offset().z == 0.3 && a.other().y == 0.5;
        }));
        check(1, "look anchors arrive unchanged", () -> has(p -> p.anchors().get(1).kind() == Anchor.Kind.LOOK && p.anchors().get(1).offset().x == 9.5));
        clear();

        // ---- entities
        command(1, "summon minecraft:armor_stand ~ ~ ~3 {NoGravity:1b,Tags:[\"arcfx\"]}");
        ask(20, "entity");
        check(10, "an effect attached to an entity arrives with that entity's id", () -> has(p -> p.spec().effect().equals("crackle")
                && Minecraft.getInstance().level.getEntity(p.anchors().get(0).entity()) != null));
        command(1, "kill @e[tag=arcfx]");
        clear();

        // ---- update and stop
        ask("beam");
        check(10, "an endless beam arrives", () -> active().size() == 1);
        ask("update");
        check(10, "an update changes it in place", () -> active().size() == 1 && has(p -> p.spec().width() == 3 && p.spec().color() == 0x00FF00));
        ask("stop");
        check(30, "stop removes it", () -> active().isEmpty());

        // ---- loops
        then(1, SOUNDS::clear);
        ask("loop");
        check(15, "a held beam plays its loop", () -> "laser_loop".equals(lastSound()));
        ask("stoploop");
        check(40, "and the held beam ends when stopped", () -> active().isEmpty());

        // ---- items
        ask("carry");
        check(10, "items riding a beam arrive", () -> list(ItemFlights.class, "FLIGHTS").size() == 2);
        then(1, ItemFlights::clear);

        // ---- range
        ask("far");
        check(15, "an effect far out of range is not sent", () -> active().isEmpty());

        // ---- walking away and back
        ask("beam");
        check(10, "endless beam is running", () -> active().size() == 1);
        command(1, "tp @s 4000 200 4000");
        ask(120, "stop");
        command(20, "tp @s 0.5 -60 0.5");
        check(160, "an effect stopped while you were away is gone when you come back", () -> active().stream().noneMatch(p -> p.spec().style().equals("laser")));
        clear();

        // ---- screen effects
        then(10, () -> fovBefore = fov());
        ask("shake");
        check(6, "camera shake moves the camera", () -> {
            Camera c = camera();
            var player = Minecraft.getInstance().player;
            return Math.abs(c.getXRot() - player.getXRot()) + Math.abs(net.minecraft.util.Mth.wrapDegrees(c.getYRot() - player.getYRot())) > 0.02;
        });
        clearScreen();
        ask(5, "recoil");
        check(8, "recoil kicks the camera up", () -> camera().getXRot() < Minecraft.getInstance().player.getXRot() - 0.5);
        clearScreen();
        ask(5, "fov");
        check(12, "fov kick widens the view", () -> fov() > fovBefore + 2);
        clearScreen();
        ask(5, "flash");
        check(8, "edge flash arrives", () -> screen(ScreenPayload.FLASH));
        clearScreen();
        hit("flesh", "arceffects:hit_marker");
        hit("cloth", "arceffects:hit_marker_cloth");
        hit("metal", "arceffects:hit_marker_metal");
        hit("shield", "arceffects:hit_marker_shield");

        // ---- particles
        command(10, "particle minecraft:flame ~ ~1 ~2 0.3 0.3 0.3 0 30 force");
        check(15, "with replacement off, vanilla particles are left alone", () -> motes() == 0);
        command(1, "arcparticles on");
        check(5, "/arcparticles on turns replacement on", ArcParticles::enabled);
        command(1, "particle minecraft:flame ~ ~1 ~2 0.3 0.3 0.3 0 30 force");
        check(10, "vanilla particles sent by the server are replaced", () -> motes() > 0);
        then(1, ArcParticles::clear);
        command(5, "setblock ~ ~ ~3 minecraft:stone");
        command(10, "setblock ~ ~ ~3 minecraft:air destroy");
        check(8, "breaking a block gives Arc fragments", () -> motes() > 0);
        command(1, "arcparticles off");
        check(5, "/arcparticles off turns it off again", () -> !ArcParticles.enabled() && motes() == 0);

        // ---- clouds
        command(1, "arcclouds storm");
        check(5, "/arcclouds storm turns generated clouds on", ArcClouds::enabled);
        command(1, "arcclouds off");
        check(5, "/arcclouds off turns them off", () -> !ArcClouds.enabled());

        then(10, () -> Minecraft.getInstance().player.connection.sendCommand("arcfxtest quit"));
        then(20, () -> {
            LOGGER.info("NETTEST DONE failures={}", failures);
            Minecraft.getInstance().stop();
        });
    }

    private static void hit(String surface, String sound) {
        then(10, SOUNDS::clear);
        ask(2, "hit_" + surface);
        check(5, "hit marker on " + surface + " shows and plays " + sound, () -> screen(ScreenPayload.HIT_MARKER) && SOUNDS.contains(sound));
        clearScreen();
    }

    private static void ask(String name) {
        ask(5, name);
    }

    private static void ask(int delay, String name) {
        command(delay, "arcfxtest " + name);
    }

    private static void command(int delay, String command) {
        then(delay, () -> Minecraft.getInstance().player.connection.sendCommand(command));
    }

    private static void clear() {
        then(2, EffectManager::clear);
    }

    private static void clearScreen() {
        then(2, () -> list(ScreenFx.class, "ACTIVE").clear());
    }

    private static void then(int delay, Runnable action) {
        STEPS.add(new Step(delay, action));
    }

    private static void check(int delay, String name, BooleanSupplier test) {
        then(delay, () -> attempt(name, test, 40));
    }

    /** A message can take a few ticks longer than usual to arrive, so a check that is not true yet is asked again. */
    private static void attempt(String name, BooleanSupplier test, int tries) {
            if (test.getAsBoolean()) {
                LOGGER.info("NETTEST PASS {}", name);
            } else if (tries > 0) {
                STEPS.addFirst(new Step(0, () -> attempt(name, test, tries - 1)));
            } else {
                failures++;
                LOGGER.error("NETTEST FAIL {}  [effects now: {}]", name, active().stream().map(p -> p.spec().effect() + "/" + p.spec().style()).limit(8).toList());
            }
    }

    private static float fov() {
        try {
            for (var method : net.minecraft.client.renderer.GameRenderer.class.getDeclaredMethods()) {
                var p = method.getParameterTypes();
                if (method.getReturnType() == double.class && p.length == 3 && p[0] == Camera.class && p[1] == float.class && p[2] == boolean.class) {
                    method.setAccessible(true);
                    return (float) (double) method.invoke(Minecraft.getInstance().gameRenderer, camera(), 1.0F, true);
                }
            }
            throw new IllegalStateException("no fov method");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object lastSound() {
        try {
            Field f = Class.forName("com.itmecasey.arceffects.client.EffectSound").getDeclaredField("last");
            f.setAccessible(true);
            return f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Camera camera() {
        return Minecraft.getInstance().gameRenderer.getMainCamera();
    }

    private static boolean screen(int kind) {
        for (Object active : list(ScreenFx.class, "ACTIVE")) {
            if (((ScreenPayload) field(active, "fx")).kind() == kind) {
                return true;
            }
        }
        return false;
    }

    private static int motes() {
        return ((Motes) field(ArcParticles.class, null, "MOTES")).count();
    }

    private static List<PlayPayload> active() {
        List<PlayPayload> out = new ArrayList<>();
        for (Object active : list(EffectManager.class, "ACTIVE")) {
            out.add((PlayPayload) field(active, "play"));
        }
        return out;
    }

    private static boolean has(Predicate<PlayPayload> test) {
        return active().stream().anyMatch(test);
    }

    private static List<?> list(Class<?> owner, String name) {
        return (List<?>) field(owner, null, name);
    }

    private static Object field(Object target, String name) {
        return field(target.getClass(), target, name);
    }

    private static Object field(Class<?> owner, Object target, String name) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
