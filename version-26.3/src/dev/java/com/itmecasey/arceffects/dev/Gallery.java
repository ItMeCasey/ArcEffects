package com.itmecasey.arceffects.dev;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.client.ScreenFx;
import com.itmecasey.arceffects.core.Catalog;
import com.itmecasey.arceffects.net.ScreenPayload;
import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development only: plays every effect in a flat world and saves a frame of each to {@code run/screenshots}, then quits.
 * {@code ARCEFFECTS_GALLERY} is "all" or a comma list of preset names; {@code ARCEFFECTS_TIMES} is "night,day" or one of them.
 * It drives the game from inside and never touches the real mouse or keyboard.
 */
public final class Gallery {
    private static final Logger LOGGER = LoggerFactory.getLogger("ArcEffects");
    private static final String WORLD = "arceffects_gallery";

    private record Step(int delay, Runnable action) {
    }

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static boolean loading;
    private static boolean planned;
    private static int idle;
    private static int wait;
    private static int g;

    private Gallery() {
    }

    public static void install() {
        BarelyCoreClient.tick(minecraft -> tick());
    }

    private static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.mouseHandler.isMouseGrabbed()) {
            minecraft.mouseHandler.releaseMouse();
        }
        if (!loading) {
            createWorld(minecraft);
        } else if (!planned) {
            if (minecraft.level != null && minecraft.player != null && minecraft.gui.screen() == null && ++idle > 80) {
                planned = true;
                g = minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
                plan();
            }
        } else if (wait > 0) {
            wait--;
        } else {
            Step step = STEPS.poll();
            if (step != null) {
                step.action().run();
                wait = STEPS.isEmpty() ? 0 : STEPS.peek().delay();
            }
        }
    }

    private static void createWorld(Minecraft minecraft) {
        if (minecraft.gui.overlay() != null || minecraft.level != null || minecraft.gui.screen() == null || ++idle < 20) {
            return;
        }
        minecraft.options.pauseOnLostFocus = false;
        minecraft.options.chatVisibility().set(ChatVisiblity.HIDDEN);
        LevelStorageSource source = minecraft.getLevelSource();
        if (source.levelExists(WORLD)) {
            try (LevelStorageSource.LevelStorageAccess access = source.createAccess(WORLD)) {
                access.deleteLevel();
            } catch (IOException e) {
                LOGGER.warn("ARCEFFECTS could not delete the old world", e);
            }
        }
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.EASY, false, false), true, WorldDataConfiguration.DEFAULT);
        loading = true;
        idle = 0;
        minecraft.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                new TitleScreen());
    }

    private static Anchor p(double x, double y, double z) {
        return Anchor.at(new Vec3(x, g + y, z));
    }

    private static List<Anchor> anchors(String name) {
        return switch (name) {
            case "chain" -> List.of(p(4.5, 1.4, 6), p(1.5, 2.8, 7.5), p(-1.5, 0.9, 5.5), p(-4.5, 2.2, 7.5));
            case "ricochet" -> List.of(p(5, 1.6, 4), p(-3, 1.6, 16));
            case "orbs", "bezier", "drain" -> List.of(p(4, 1, 6), p(-4, 1, 6));
            case "fire", "water" -> List.of(p(4.5, 2.7, 6), p(-4.5, 2.7, 6));
            case "flamethrower" -> List.of(p(6.5, 1.2, 7), p(-5.5, 2.9, 7));
            case "tether" -> List.of(p(4, 2.6, 6), p(-4, 2.6, 6));
            case "shockwave", "scorch", "ground_crawl", "pillar" -> List.of(p(0.5, 0, 7));
            case "vortex" -> List.of(p(0.5, 0, 6));
            case "burst" -> List.of(p(0.5, 2, 6));
            case "dome" -> List.of(p(0.5, 1, 7));
            case "portal" -> List.of(p(0.5, 2, 6), p(0.5, 2, 5));
            case "charge_up" -> List.of(p(0.5, 1.7, 4.5));
            case "web" -> List.of(p(3.5, 1, 6), p(1.5, 3, 7), p(0.5, 0.8, 5), p(-1.5, 2.6, 6), p(-3, 1, 7));
            case "trail" -> List.of(p(-3.5, 2.6, 6), p(-2, 3.1, 6.3), p(-0.5, 2.9, 6.6), p(1, 2.1, 6.8), p(2.3, 1.4, 6.6), p(3.5, 1.1, 6), p(4.6, 1.4, 5.4));
            case "crackle", "orbit" -> List.of(p(0.2, 0, 3.7), p(0.8, 1.95, 4.3));
            case "outline_arcs", "dissolve", "materialize" -> List.of(p(0, 0, 4), p(1, 1, 5));
            default -> List.of(p(4.5, 1.6, 6), p(-4.5, 1.6, 6));
        };
    }

    private static int ageFor(String name) {
        return switch (name) {
            case "fire", "water" -> 55;
            case "flamethrower" -> 60;
            case "shockwave" -> 7;
            case "burst" -> 5;
            case "railgun" -> 9;
            case "scorch" -> 25;
            case "dissolve" -> 21;
            case "materialize" -> 26;
            case "charge_up" -> 44;
            case "ground_crawl" -> 19;
            case "pillar" -> 17;
            case "chain" -> 15;
            default -> 10;
        };
    }

    /** Puts the camera where this effect is best seen. */
    private static void frame(String name) {
        String where = switch (name) {
            case "shockwave", "scorch", "ground_crawl", "vortex" -> "0.5 " + (g + 2.6) + " -0.5 0 28";
            case "dome" -> "0.5 " + (g + 1.3) + " -0.5 0 12";
            case "pillar" -> "0.5 " + (g + 1.5) + " -7 0 -16";
            case "crackle", "orbit" -> "1.7 " + (g + 0.3) + " 1.2 25 8";
            case "outline_arcs", "dissolve", "materialize" -> "1.9 " + (g + 0.3) + " 2 34 24";
            case "charge_up" -> "0.5 " + (g + 0.1) + " 1 0 0";
            case "tractor" -> "-6.5 " + (g + 0.9) + " 1.5 -42 3";
            case "ricochet" -> "0.5 " + (g + 4.2) + " -2 0 28";
            default -> "0.5 " + (g + 0.4) + " -0.2 0 0";
        };
        server("tp @p " + where);
    }

    private static void props(String name) {
        server("kill @e[type=!player]", "fill -10 " + g + " 2 10 " + (g + 6) + " 18 air");
        switch (name) {
            case "ricochet" -> server("fill -8 " + g + " 10 8 " + (g + 3) + " 10 stone_bricks");
            case "crackle", "orbit" -> server("summon zombie 0.5 " + g + " 4 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[200f,0f],equipment:{head:{id:\"minecraft:leather_helmet\"}}}");
            case "outline_arcs" -> server("setblock 0 " + g + " 4 crafting_table");
            case "dissolve" -> server("setblock 0 " + g + " 4 amethyst_block");
            case "ground_crawl" -> server("fill -3 " + g + " 9 -2 " + g + " 10 stone", "fill 3 " + g + " 5 4 " + g + " 6 stone");
            default -> { }
        }
    }

    private static void plan() {
        String want = System.getenv("ARCEFFECTS_GALLERY");
        String times = System.getenv().getOrDefault("ARCEFFECTS_TIMES", "night,day");
        List<String> names = want.equals("all") ? List.copyOf(Catalog.presets().keySet()) : List.of(want.split(","));
        then(1, () -> {
            server("weather clear", "gamemode spectator @p");
            hide(true);
        });
        for (String time : times.split(",")) {
            then(5, () -> server("time set " + (time.equals("day") ? "noon" : "midnight")));
            for (String name : names) {
                if (name.startsWith("fp_") || name.equals("flash")) {
                    continue;
                }
                then(2, () -> {
                    EffectManager.clear();
                    props(name);
                    frame(name);
                });
                // long enough for the poof of the previous scene's mobs to clear
                then(45, () -> {
                    var builder = ArcEffects.preset(name);
                    anchors(name).forEach(builder::to);
                    EffectManager.play(builder.message());
                });
                shot(ageFor(name), time + "_" + name);
            }
            for (String name : names) {
                if (name.startsWith("fp_")) {
                    String preset = name.substring(3);
                    then(2, () -> {
                        EffectManager.clear();
                        hide(false);
                        server("kill @e[type=!player]", "gamemode creative @p", "item replace entity @p weapon.mainhand with blaze_rod", "tp @p 0.5 " + g + " -0.5 0 3");
                        Minecraft.getInstance().player.getInventory().setSelectedSlot(0);
                    });
                    then(220, () -> {
                        var player = Minecraft.getInstance().player;
                        EffectManager.play(ArcEffects.preset(preset).from(Anchor.hand(player, InteractionHand.MAIN_HAND)).to(p(0.5, 1.7, 9)).life(40).message());
                    });
                    shot(12, time + "_" + name);
                    then(2, () -> {
                        hide(true);
                        server("gamemode spectator @p");
                    });
                } else if (name.equals("flash")) {
                    then(2, () -> {
                        EffectManager.clear();
                        hide(false);
                    });
                    then(10, () -> ScreenFx.add(new ScreenPayload(ScreenPayload.FLASH, 1, 40, 0xFF3020)));
                    shot(5, time + "_flash");
                    shot(9, time + "_flash_later");
                    then(45, () -> hide(true));
                }
            }
        }
        then(30, () -> {
            LOGGER.info("ARCEFFECTS-GALLERY done");
            Minecraft.getInstance().stop();
        });
    }

    private static void hide(boolean hidden) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.hud.isHidden() != hidden) {
            minecraft.gui.hud.toggle();
        }
    }

    private static void then(int delay, Runnable action) {
        STEPS.add(new Step(delay, action));
    }

    private static void shot(int delay, String name) {
        then(delay, () -> {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.gui.hud.getChat().clearMessages(false);
            Screenshot.grab(minecraft.gameDirectory, "arcfx_" + name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1,
                    message -> LOGGER.info("ARCEFFECTS saved {}", name));
        });
    }

    private static void server(String... commands) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            server.execute(() -> {
                for (String command : commands) {
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
                }
            });
        }
    }
}
