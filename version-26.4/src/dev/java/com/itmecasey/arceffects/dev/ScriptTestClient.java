package com.itmecasey.arceffects.dev;

import com.itmecasey.arceffects.client.ArcClouds;
import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.net.PlayPayload;
import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import java.lang.reflect.Field;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development only: the client half of {@code scripts/scripting_test.py}. Joins the dedicated test server, which has a
 * datapack of authored effects and triggers, does the things that should set them off, and checks what arrives. Prints
 * {@code SCRIPTTEST PASS} or {@code SCRIPTTEST FAIL} lines, and drives the game from inside: no real mouse or keyboard.
 */
public final class ScriptTestClient {
    private static final Logger LOGGER = LoggerFactory.getLogger("ArcEffects");

    private record Step(int delay, Runnable action) {
    }

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static boolean connecting, planned;
    private static int idle, wait, failures;
    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> completions;

    private ScriptTestClient() {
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
            if (minecraft.gui.overlay() == null && minecraft.gui.screen() != null && minecraft.level == null && ++idle > 40) {
                connecting = true;
                idle = 0;
                minecraft.options.pauseOnLostFocus = false;
                String address = System.getenv("ARCEFFECTS_SCRIPTTEST");
                ConnectScreen.startConnecting(new TitleScreen(), minecraft, ServerAddress.parseString(address),
                        new ServerData("Arc Effects test", address, ServerData.Type.OTHER), false, null);
            }
        } else if (!planned) {
            if (minecraft.level != null && minecraft.player != null && minecraft.gui.screen() == null && ++idle > 120) {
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
        command(1, "gamerule send_command_feedback false");
        command(5, "gamemode creative");
        command(5, "time set noon");
        command(5, "weather clear");
        command(5, "tp @s 0.5 -60 0.5 0 22");
        check(60, "nothing is playing to begin with", () -> active().isEmpty());

        // ---- a trigger plays a layered datapack effect from an item use, and its damage lands
        command(1, "summon minecraft:pig 0.5 -60 3.5 {NoAI:1b,Silent:1b}");
        command(5, "item replace entity @s weapon.mainhand with minecraft:blaze_rod");
        check(30, "the pig starts at full health", () -> pig() != null && pig().getHealth() == 10);
        use();
        check(8, "an item use fires the trigger and the first layer reaches the client", () -> has("part_orb", 0xFF0000));
        check(12, "a later layer on the timeline arrives too", () -> has("part_ring", 0xFFAA00));
        check(1, "a helix beam part arrives with its path and style", () -> active().stream().anyMatch(p -> p.spec().path().equals("helix") && p.spec().style().equals("laser")));
        check(20, "the damage layer hurt the pig on the server", () -> {
            LOGGER.info("SCRIPTTEST pig {} at {} health {}, player at {}, playing {}", pig(), pig() == null ? null : pig().position(),
                    pig() == null ? null : pig().getHealth(), mc.player.position(), active());
            return pig() != null && pig().getHealth() == 4;
        });
        check(1, "damage from an effect does not set off hit_entity", () -> !marked(0x11));
        clear(100);

        // ---- hit_entity and kill
        then(5, () -> mc.gameMode.attack(mc.player, pig()));
        check(15, "hit_entity", () -> marked(0x11));
        command(30, "data merge entity @e[type=minecraft:pig,sort=nearest,limit=1] {Health:0.5f}");
        then(20, () -> mc.gameMode.attack(mc.player, pig()));
        check(15, "kill", () -> marked(0x22));
        clear(5);
        command(1, "kill @e[type=!minecraft:player]");

        // ---- blocks
        command(10, "item replace entity @s weapon.mainhand with minecraft:gold_block");
        then(15, () -> click(new BlockPos(0, -61, 2)));
        check(15, "block_place", () -> marked(0x33));
        command(5, "item replace entity @s weapon.mainhand with minecraft:air");
        then(15, () -> mc.gameMode.startDestroyBlock(new BlockPos(0, -60, 2), Direction.UP));
        check(15, "block_break", () -> marked(0x44));
        command(5, "setblock 2 -60 2 minecraft:diamond_block");
        then(15, () -> click(new BlockPos(2, -60, 2)));
        check(15, "block_click, right", () -> marked(0x55));
        command(5, "setblock -2 -60 2 minecraft:emerald_block");
        then(15, () -> mc.gameMode.startDestroyBlock(new BlockPos(-2, -60, 2), Direction.UP));
        check(15, "block_click, left", () -> marked(0x66));
        command(5, "summon minecraft:snowball 0.5 -56 5.5 {Motion:[0d,-0.6d,0d]}");
        check(50, "projectile_impact", () -> marked(0x77));
        clear(5);

        // ---- the watched-for triggers
        command(5, "tp @s 40.5 -60 0.5");
        check(30, "enter_area", () -> marked(0x88));
        command(5, "tp @s 0.5 -60 0.5 0 15");
        command(5, "setblock 4 -60 4 minecraft:lodestone");
        check(60, "block_ambient starts at the block", () -> marked(0xAA));
        command(5, "setblock 4 -60 4 minecraft:air");
        check(60, "block_ambient stops when the block is gone", () -> !marked(0xAA));

        // ---- break_blocks is off unless the server allows it
        command(5, "setblock 8 -60 8 minecraft:dirt");
        command(10, "arcfx play test:breaker 8.5 -59.5 8.5");
        check(30, "break_blocks does nothing with the default config", () -> mc.level.getBlockState(new BlockPos(8, -60, 8)).is(net.minecraft.world.level.block.Blocks.DIRT));

        // ---- the command
        // this version sends clients their own copy of the command tree, and asks the server for suggestions
        then(5, () -> completions = mc.player.connection.commandSuggestions()
                .parse("arcfx play test:lay", mc.player.connection.getSuggestionsProvider()).computeSuggestions());
        check(40, "/arcfx play tab-completes effect ids on the client", () -> completions.isDone() && !completions.isCompletedExceptionally()
                && completions.join().getList().stream().anyMatch(s -> s.getText().equals("test:layered")));
        command(5, "arcfx play test:lasting 0.5 -59 8.5");
        check(20, "/arcfx play", () -> has("dome", 0x40C8FF));
        check(120, "a lasting effect stays", () -> has("dome", 0x40C8FF));
        command(5, "arcfx stop test:lasting");
        check(40, "/arcfx stop", () -> !has("dome", 0x40C8FF));

        // ---- /reload
        clear(5);
        command(5, "arcfxscript define");
        command(10, "arcfxscript edit");
        command(10, "reload");
        command(200, "arcfx play test:layered 0.5 -60 30.5");
        check(15, "/reload picks up the edited file", () -> has("part_orb", 0x00FF00));
        check(1, "and the old version of it is gone", () -> !has("part_orb", 0xFF0000));
        clear(60);

        // ---- the runtime API
        command(5, "arcfxscript check");
        check(20, "runtime definitions survive /reload; play, stop and listeners work", () -> marked(0xCC));
        clear(5);
        command(5, "setblock 2 -60 2 minecraft:diamond_block");
        then(15, () -> click(new BlockPos(2, -60, 2)));
        check(15, "a datapack trigger a script disabled does not fire", () -> !marked(0x55));
        command(5, "setblock 2 -60 2 minecraft:iron_block");
        then(15, () -> click(new BlockPos(2, -60, 2)));
        check(15, "a trigger defined at runtime fires", () -> marked(0xBB));
        clear(5);
        command(5, "arcfxscript clear");
        check(20, "clear(owner) takes back its definitions and its disable", () -> marked(0xDD));
        clear(5);
        command(5, "setblock 2 -60 2 minecraft:air");

        // ---- weather, with the clouds layer
        check(5, "the server has not turned generated clouds on yet", () -> !ArcClouds.enabled());
        command(5, "weather thunder");
        check(400, "weather_change", () -> marked(0x99));
        check(1, "a clouds layer turns generated clouds on for the player", ArcClouds::enabled);
        command(5, "arcfx stop");
        command(5, "weather clear");
        check(400, "the clear-weather effect turns them off again", () -> !ArcClouds.enabled());
        clear(5);

        // ---- pictures of the example pack
        command(5, "time set midnight");
        command(5, "tp @s 0.5 -58 -3.5 0 14");
        command(5, "gamemode spectator");
        command(5, "gamemode creative");
        then(5, () -> mc.player.getAbilities().flying = true);
        command(5, "item replace entity @s weapon.mainhand with minecraft:blaze_rod[custom_name=\"Void Staff\"]");
        then(60, () -> mc.gui.hud.getChat().clearMessages(false));
        use();
        check(14, "the example pack's Void Staff plays its layered effect", () -> has("part_ring", 0xC080FF));
        shot(4, "void_strike");
        clear(120);
        command(5, "item replace entity @s weapon.mainhand with minecraft:air");
        then(5, () -> mc.player.getAbilities().flying = true);
        command(5, "tp @s 0.5 -54 -6.5 0 12");
        command(40, "arcfx play example:boss_entrance 0.5 -60 16.5");
        then(1, () -> mc.gui.hud.getChat().clearMessages(false));
        check(78, "the example boss entrance reaches its later layers", () -> has("pillar", 0xFF3020));
        shot(8, "boss_entrance");
        command(20, "arcfx stop");
        command(5, "setblock 0 -60 2 minecraft:lodestone");
        command(5, "tp @s 0.5 -58.5 -2.5 0 22");
        then(50, () -> mc.player.getAbilities().flying = true);
        shot(30, "ritual_altar");

        then(20, () -> {
            mc.player.connection.sendCommand("arcfxscript quit");
            LOGGER.info("SCRIPTTEST DONE failures={}", failures);
        });
        then(40, mc::stop);
    }

    // ---- steps

    private static void then(int delay, Runnable action) {
        STEPS.add(new Step(delay, action));
    }

    private static void command(int delay, String command) {
        then(delay, () -> Minecraft.getInstance().player.connection.sendCommand(command));
    }

    private static void check(int delay, String what, BooleanSupplier test) {
        then(delay, () -> {
            boolean ok = test.getAsBoolean();
            if (!ok) {
                failures++;
            }
            LOGGER.info("SCRIPTTEST {} {}", ok ? "PASS" : "FAIL", what);
        });
    }

    private static void clear(int delay) {
        then(delay, EffectManager::clear);
    }

    private static void use() {
        then(5, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        });
    }

    private static void click(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
    }

    private static void shot(int delay, String name) {
        then(delay, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.gui.hud.getChat().clearMessages(false);
            Screenshot.grab(mc.gameDirectory, "scripting_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1,
                    message -> LOGGER.info("SCRIPTTEST saved {}", name));
        });
    }

    // ---- what the client has

    private static Pig pig() {
        for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
            // the one the test summoned: a world can have pigs of its own
            if (entity instanceof Pig pig && ((LivingEntity) pig).getHealth() > 0 && pig.position().distanceToSqr(0.5, -60, 3.5) < 4) {
                return pig;
            }
        }
        return null;
    }

    private static boolean marked(int color) {
        return has("burst", color);
    }

    private static boolean has(String effect, int color) {
        return active().stream().anyMatch(p -> p.spec().effect().equals(effect) && p.spec().color() == color && !stopping(p));
    }

    private static boolean stopping(PlayPayload play) {
        for (Object active : list()) {
            if (field(active, "play") == play) {
                return (long) field(active, "stopAt") != Long.MAX_VALUE;
            }
        }
        return false;
    }

    private static List<PlayPayload> active() {
        List<PlayPayload> out = new ArrayList<>();
        for (Object active : list()) {
            out.add((PlayPayload) field(active, "play"));
        }
        return out;
    }

    private static List<?> list() {
        return (List<?>) field(EffectManager.class, null, "ACTIVE");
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
