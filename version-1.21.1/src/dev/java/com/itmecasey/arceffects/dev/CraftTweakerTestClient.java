package com.itmecasey.arceffects.dev;

import com.itmecasey.arceffects.client.ArcClouds;
import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.net.PlayPayload;
import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Pig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development only: the client half of {@code scripts/crafttweaker_test.py}. Joins a dedicated test server that runs CraftTweaker with
 * the scripts from {@code scripts/crafttweaker_test/}, uses the items those scripts listen for, and checks what arrives. Drives the game
 * from inside: no real mouse or keyboard.
 */
public final class CraftTweakerTestClient {
    private static final Logger LOGGER = LoggerFactory.getLogger("ArcEffects");

    private record Step(int delay, Runnable action) {
    }

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static boolean connecting, planned;
    private static int idle, wait, failures;

    private CraftTweakerTestClient() {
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
                String address = System.getenv("ARCEFFECTS_CRAFTTWEAKERTEST");
                ConnectScreen.startConnecting(new TitleScreen(), minecraft, ServerAddress.parseString(address),
                        new ServerData("Arc Effects test", address, ServerData.Type.OTHER), false, null);
            }
        } else if (!planned) {
            if (minecraft.level != null && minecraft.player != null && minecraft.screen == null && ++idle > 120) {
                planned = true;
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
                    LOGGER.error("SCRIPTTEST FAIL exception in a step", e);
                    failures++;
                }
                wait = STEPS.isEmpty() ? 0 : STEPS.peek().delay();
            }
        }
    }

    private static void plan() {
        Minecraft mc = Minecraft.getInstance();
        command(1, "gamerule sendCommandFeedback false");
        command(5, "gamemode creative");
        // every recipe up front, so no "new recipes" toast is over the picture at the end
        command(5, "recipe give @s *");
        command(5, "time set noon");
        command(5, "weather clear");
        command(5, "tp @s 0.5 -60 0.5 0 22");
        check(60, "nothing is playing to begin with", () -> active().isEmpty());

        // a trigger and an effect, both defined by a server script; the damage layer runs on the server
        command(1, "summon minecraft:pig 0.5 -60 3.5 {NoAI:1b,Silent:1b}");
        hold(5, "minecraft:blaze_rod");
        check(30, "the pig starts at full health", () -> pig() != null && pig().getHealth() == 10);
        use();
        check(8, "a script trigger plays a script-defined effect and the client sees it", () -> has("part_orb", 0xFF0000));
        check(12, "a later layer of it arrives too", () -> has("part_ring", 0xFFAA00));
        check(20, "its damage layer hurt the pig on the server", () -> pig() != null && pig().getHealth() == 4);
        clear(100);
        command(1, "kill @e[type=!minecraft:player]");

        // play() from the function of an on('start'), with the player from the event
        hold(10, "minecraft:stick");
        use();
        check(15, "play(preset).from(player).to(x, y, z) with overrides", () -> active().stream().anyMatch(p -> p.spec().color() == 0x00FF01 && p.spec().width() == 2f));
        clear(5);
        hold(10, "minecraft:bone");
        use();
        check(15, "play(id).at(player).toLook(32).color(...)", () -> has("burst", 0x000022));
        clear(5);

        // handles
        hold(10, "minecraft:feather");
        use();
        check(30, "start() of a lasting effect", () -> has("dome", 0x000077));
        then(60, () -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
        check(40, "handle.stop() from a later event", () -> !has("dome", 0x000077));
        clear(5);

        // listeners
        hold(10, "minecraft:slime_ball");
        use();
        check(10, "the watched effect plays", () -> has("burst", 0x000044));
        check(40, "on('end', id, fn) runs when it finishes", () -> has("burst", 0x000033));
        clear(5);

        // clouds
        check(5, "generated clouds are off", () -> !ArcClouds.enabled());
        hold(10, "minecraft:coal");
        use();
        check(20, "clouds(player, 'storm') from a script", ArcClouds::enabled);
        hold(10, "minecraft:charcoal");
        use();
        check(20, "clouds(player, 'off') from a script", () -> !ArcClouds.enabled());
        clear(5);

        // JSON text, an effect written out in place, and a trigger the script took back
        hold(10, "minecraft:gunpowder");
        use();
        check(15, "an effect and trigger defined as JSON text", () -> has("burst", 0x000011));
        clear(5);
        hold(10, "minecraft:leather");
        use();
        check(15, "play({...}) with a ZenScript map", () -> has("burst", 0x000099));
        clear(5);
        hold(10, "minecraft:clay_ball");
        use();
        check(15, "a trigger removed with removeTrigger does not fire", () -> active().isEmpty());
        clear(5);

        // reload: the old definitions and listeners go, the new ones come
        hold(10, "minecraft:brick");
        use();
        check(15, "before the reload the trigger plays the first version", () -> has("burst", 0x000055));
        rewrite("#000055", "#000066", "minecraft:brick", "minecraft:flint");
        clear(5);
        command(10, "reload");
        then(300, () -> {
        });
        use();
        check(15, "after /reload the trigger the script no longer defines is gone", () -> !has("burst", 0x000055) && !has("burst", 0x000066));
        hold(10, "minecraft:flint");
        use();
        check(15, "after /reload the script's new trigger plays, once", () -> count("burst", 0x000066) == 1);
        clear(5);
        hold(30, "minecraft:slime_ball");
        use();
        check(50, "listeners did not stack on reload", () -> count("burst", 0x000033) == 1);
        clear(5);
        command(10, "reload");
        then(300, () -> {
        });
        hold(10, "minecraft:flint");
        use();
        check(15, "after a second /reload the trigger still plays once", () -> count("burst", 0x000066) == 1);
        clear(5);
        hold(30, "minecraft:slime_ball");
        use();
        check(50, "listeners did not stack on a second reload", () -> count("burst", 0x000033) == 1);
        clear(5);
        hold(30, "minecraft:stick");
        use();
        check(15, "a listener that plays a beam still plays one", () -> count("beam", 0x00FF01) == 1);
        clear(5);

        // a picture
        command(5, "time set midnight");
        command(5, "tp @s 0.5 -57 -6.5 0 18");
        command(5, "gamemode spectator");
        command(5, "gamemode creative");
        then(5, () -> mc.player.getAbilities().flying = true);
        hold(5, "minecraft:amethyst_shard");
        then(80, () -> mc.gui.getChat().clearMessages(false));
        use();
        check(14, "the showcase effect plays", () -> has("part_orb", 0xC080FF));
        shot(3, "void_strike");

        then(20, () -> {
            mc.player.connection.sendCommand("arcfxscript quit");
            LOGGER.info("SCRIPTTEST DONE failures={}", failures);
        });
        then(40, mc::stop);
    }

    private static void rewrite(String color, String newColor, String item, String newItem) {
        then(5, () -> {
            Path file = Path.of(System.getenv("ARCEFFECTS_CRAFTTWEAKERDIR"), "reloaded.zs");
            try {
                Files.writeString(file, Files.readString(file).replace(color, newColor).replace(item, newItem));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static void then(int delay, Runnable action) {
        STEPS.add(new Step(delay, action));
    }

    private static void command(int delay, String command) {
        then(delay, () -> Minecraft.getInstance().player.connection.sendCommand(command));
    }

    private static void hold(int delay, String item) {
        command(delay, "item replace entity @s weapon.mainhand with " + item);
    }

    private static void check(int delay, String what, BooleanSupplier test) {
        then(delay, () -> {
            boolean ok = test.getAsBoolean();
            if (!ok) {
                failures++;
            }
            LOGGER.info("SCRIPTTEST {} {}", ok ? "PASS" : "FAIL", what);
            if (!ok) {
                LOGGER.info("SCRIPTTEST playing: {}", active());
            }
        });
    }

    private static void clear(int delay) {
        then(delay, EffectManager::clear);
    }

    private static void use() {
        then(15, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        });
    }

    private static void shot(int delay, String name) {
        then(delay, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.gui.getChat().clearMessages(false);
            Screenshot.grab(mc.gameDirectory, "crafttweaker_" + name + ".png", mc.getMainRenderTarget(),
                    message -> LOGGER.info("SCRIPTTEST saved {}", name));
        });
    }

    private static Pig pig() {
        for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
            if (entity instanceof Pig pig && pig.getHealth() > 0 && pig.position().distanceToSqr(0.5, -60, 3.5) < 4) {
                return pig;
            }
        }
        return null;
    }

    private static boolean has(String effect, int color) {
        return count(effect, color) > 0;
    }

    private static long count(String effect, int color) {
        long n = 0;
        for (Object active : list()) {
            PlayPayload play = (PlayPayload) field(active.getClass(), active, "play");
            if (play.spec().effect().equals(effect) && play.spec().color() == color && (long) field(active.getClass(), active, "stopAt") == Long.MAX_VALUE) {
                n++;
            }
        }
        return n;
    }

    private static List<PlayPayload> active() {
        List<PlayPayload> out = new ArrayList<>();
        for (Object active : list()) {
            out.add((PlayPayload) field(active.getClass(), active, "play"));
        }
        return out;
    }

    private static List<?> list() {
        return (List<?>) field(EffectManager.class, null, "ACTIVE");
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
