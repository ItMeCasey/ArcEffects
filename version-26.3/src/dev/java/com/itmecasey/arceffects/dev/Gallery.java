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
import com.itmecasey.arceffects.client.ArcParticles;
import com.itmecasey.arceffects.client.ArcClouds;
import com.itmecasey.arceffects.core.Clouds;
import com.itmecasey.arceffects.core.Motes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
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

    static boolean holdUse;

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
        if (holdUse) {
            minecraft.options.keyUse.setDown(true);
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
            case "candle" -> List.of(p(0.5, 0.45, 3.5));
            case "torch" -> List.of(p(0.5, 1.02, 3.5));
            case "campfire" -> List.of(p(0.5, 0.3, 4.5));
            case "bonfire" -> List.of(p(0.5, 0.98, 6.5));
            case "explosion", "water_explosion" -> List.of(p(0.5, 0, 9));
            case "mushroom" -> List.of(p(0.5, 0, 17));
            case "bullet", "pulse" -> List.of(p(5.5, 1.6, 6), p(-5, 1.6, 6));
            case "hit_marker" -> List.of(p(0.5, 1.6, 5));
            case "lightning_strike" -> List.of(p(0.5, 0, 52));
            case "tornado" -> List.of(p(0.5, 0, 48));
            case "smoke_column" -> List.of(p(-2, 0, 32));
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
            case "outline_arcs", "outline_storm", "outline_scan", "outline_pulse", "outline_glitch", "dissolve", "materialize" -> List.of(p(0, 0, 4), p(1, 1, 5));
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
            case "outline_arcs", "outline_storm", "outline_scan", "outline_pulse", "outline_glitch", "dissolve", "materialize" -> "1.9 " + (g + 0.3) + " 2 34 24";
            case "charge_up" -> "0.5 " + (g + 0.1) + " 1 0 0";
            case "candle" -> "0.5 " + (g - 0.82) + " 2.55 0 12";
            case "torch" -> "0.5 " + (g - 0.1) + " 1.6 0 6";
            case "campfire" -> "0.5 " + (g - 0.1) + " 1.5 0 12";
            case "bonfire" -> "0.5 " + (g + 1.0) + " 0 0 4";
            case "explosion", "water_explosion" -> "0.5 " + (g + 1.2) + " -0.5 0 -2";
            case "mushroom" -> "0.5 " + (g + 2.5) + " -3 0 -12";
            case "lightning_strike" -> "0.5 " + (g + 2.5) + " -2 0 -21";
            case "tornado" -> "0.5 " + (g + 2.5) + " -2 0 -14";
            case "smoke_column" -> "0.5 " + (g + 2.5) + " -2 0 -12";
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
            case "outline_arcs", "outline_storm", "outline_scan", "outline_pulse", "outline_glitch" -> server("setblock 0 " + g + " 4 crafting_table");
            case "candle" -> server("setblock 0 " + g + " 3 candle");
            case "torch" -> server("setblock 0 " + g + " 3 oak_fence");
            case "campfire" -> server("setblock 0 " + g + " 4 campfire[lit=false]");
            case "bonfire" -> server("fill -1 " + g + " 5 1 " + g + " 7 oak_log[axis=x]");
            case "dissolve", "materialize" -> server("setblock 0 " + g + " 4 amethyst_block");
            case "ground_crawl" -> server("fill -3 " + g + " 9 -2 " + g + " 10 stone", "fill 3 " + g + " 5 4 " + g + " 6 stone");
            default -> { }
        }
    }

    private static void plan() {
        String want = System.getenv("ARCEFFECTS_GALLERY");
        String timesEnv = System.getenv().getOrDefault("ARCEFFECTS_TIMES", "night,day");
        List<String> presets = want.equals("all") ? List.copyOf(Catalog.presets().keySet()) : List.of(want.split(","));
        String times = want.equals("particles") || want.equals("extras") || want.equals("compare") || want.equals("bench") ? "" : timesEnv;
        List<String> names = presets;
        then(1, () -> {
            server("weather clear", "gamemode spectator @p");
            hide(true);
        });
        if (want.equals("bench")) {
            Bench.plan(g);
        } else if (want.equals("compare")) {
            Compare.plan(g);
        } else if (want.equals("extras")) {
            extras();
        } else if (want.equals("particles")) {
            particlePages();
        }
        for (String time : times.isEmpty() ? new String[0] : times.split(",")) {
            then(5, () -> server("time set " + (time.equals("day") ? "noon" : "midnight")));
            for (String name : names) {
                if (name.startsWith("fp_") || name.equals("flash") || name.equals("crosshair_hit")) {
                    continue;
                }
                then(2, () -> {
                    EffectManager.clear();
                    if (name.contains("#mob")) {
                        props("crackle");
                        frame("crackle");
                    } else {
                        props(base(name));
                        frame(base(name));
                    }
                });
                // long enough for the poof of the previous scene's mobs to clear
                then(45, () -> {
                    var builder = ArcEffects.preset(base(name));
                    if (name.contains("@")) {
                        builder.color(Integer.parseInt(name.substring(name.indexOf('@') + 1).split("[~#]")[0], 16));
                    }
                    (name.contains("#mob") ? anchors("crackle") : anchors(base(name))).forEach(builder::to);
                    EffectManager.play(builder.message());
                });
                shot(name.contains("~") ? Integer.parseInt(name.substring(name.indexOf('~') + 1)) : ageFor(base(name)), time + "_" + name);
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
                } else if (name.equals("crosshair_hit")) {
                    then(2, () -> {
                        EffectManager.clear();
                        hide(false);
                        server("kill @e[type=!player]", "gamemode creative @p", "clear @p", "tp @p 0.5 " + g + " -0.5 0 3");
                    });
                    then(220, () -> ScreenFx.add(new ScreenPayload(ScreenPayload.HIT_MARKER, 0, 40, 0xFF3030)));
                    shot(8, time + "_crosshair_hit");
                    then(45, () -> {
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

    /** "fire@2070FF" is the fire preset in that color. */
    private static String base(String name) {
        return name.split("[@~#]")[0];
    }

    /**
     * Every replaced particle, twelve to a frame in name order, left to right and top to bottom. Plain particle types are
     * spawned through the level, which also proves the mixin takes them; ones that need options are added directly.
     */
    private static void particlePages() {
        List<String> ids = Motes.TYPES.keySet().stream().sorted().toList();
        then(5, () -> {
            server("time set midnight");
            ArcParticles.setEnabled(true);
            server("kill @e[type=!player]", "tp @p 0.5 " + g + " -0.6 0 0");
        });
        for (int start = 0; start < ids.size(); start += 12) {
            List<String> page = ids.subList(start, Math.min(ids.size(), start + 12));
            LOGGER.info("ARCEFFECTS page {} = {}", start / 12, page);
            then(2, ArcParticles::clear);
            for (int frame = 0; frame < 9; frame++) {
                then(frame == 0 ? 25 : 4, () -> {
                    for (int i = 0; i < page.size(); i++) {
                        spawn(page.get(i), 3.9 - (i % 4) * 2.6, g + 3.45 - (i / 4) * 1.55, 4.6);
                    }
                });
            }
            shot(3, String.format("particles_%02d", start / 12));
        }
    }

    private static void spawn(String id, double x, double y, double z) {
        var type = BuiltInRegistries.PARTICLE_TYPE.getValue(Identifier.withDefaultNamespace(id));
        var random = Minecraft.getInstance().level.getRandom();
        double px = x + (random.nextDouble() - 0.5) * 0.7, py = y + (random.nextDouble() - 0.5) * 0.5;
        if (type instanceof SimpleParticleType simple) {
            switch (id) {
                case "portal", "enchant", "nautilus", "vault_connection", "ominous_spawning" ->
                        Minecraft.getInstance().level.addParticle(simple, x, y, z, px - x + 0.8, py - y + 0.5, 0);
                default -> Minecraft.getInstance().level.addParticle(simple, px, py, z, 0, 0, 0);
            }
        } else {
            ArcParticles.sample(id, px, py, z);
        }
    }

    /** Each cloud style, the weather response, and a few effects with their light on. */
    private static void extras() {
        record Sky(String name, String style, String time, String weather, int settle) {
        }
        List<Sky> skies = List.of(new Sky("1_fluffy", "fluffy", "noon", "clear", 40), new Sky("2_overcast", "overcast", "noon", "clear", 30),
                new Sky("3_sunset", "sunset", "12300", "clear", 30), new Sky("4_swirl", "swirl", "noon", "clear", 30),
                new Sky("4b_storm", "storm", "noon", "clear", 40),
                new Sky("5_fluffy_rain", "fluffy", "noon", "rain", 160), new Sky("6_storm_thunder", "storm", "noon", "thunder", 160));
        then(5, () -> {
            var options = Minecraft.getInstance().options;
            options.framerateLimit().set(260);
            options.enableVsync().set(false);
            options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
            ArcClouds.off();
            server("time set noon", "weather clear", "tp @p 0.5 " + (g + 40) + " 0.5 25 -16");
        });
        then(150, () -> LOGGER.info("ARCEFFECTS-COST baseline, vanilla clouds, {} fps", Minecraft.getInstance().getFps()));
        for (Sky sky : skies) {
            then(5, () -> {
                ArcClouds.set(Clouds.PRESETS.get(sky.style));
                server("time set " + sky.time, "weather " + sky.weather, "tp @p 0.5 " + (g + 40) + " 0.5 25 -16");
            });
            then(sky.settle - 1, ArcClouds::takeAverageMillis);
            then(60, () -> LOGGER.info("ARCEFFECTS-COST {} build {} ms/frame, {} fps", sky.name,
                    String.format("%.2f", ArcClouds.takeAverageMillis()), Minecraft.getInstance().getFps()));
            shot(1, "extra_clouds_" + sky.name);
        }
        then(2, () -> {
            ArcClouds.off();
            server("time set midnight", "weather clear");
        });
        record Lit(String name, String preset, double x, double y, double z, float light) {
        }
        List<Lit> lits = List.of(new Lit("7_campfire", "campfire", 0.5, 1.3, 6.5, 9), new Lit("8_campfire_blue", "campfire@2070FF", 0.5, 1.3, 6.5, 9),
                new Lit("9a_orbit_off", "portal", 0.5, 2.6, 6.5, 0), new Lit("9b_orbit_on", "portal", 0.5, 2.6, 6.5, 9));
        for (Lit lit : lits) {
            then(5, () -> {
                EffectManager.clear();
                server("kill @e[type=!player]", "fill -8 " + g + " 2 9 " + (g + 6) + " 14 air", "fill -7 " + g + " 11 8 " + (g + 5) + " 11 stone",
                        "fill 0 " + g + " 6 0 " + g + " 6 stone", "tp @p 0.5 " + (g + 1.2) + " -0.5 0 12");
            });
            then(70, () -> {
                var builder = ArcEffects.preset(base(lit.preset)).to(p(lit.x, lit.y, lit.z)).light(lit.light);
                if (lit.preset.contains("@")) {
                    builder.color(Integer.parseInt(lit.preset.split("@")[1], 16));
                }
                EffectManager.play(builder.message());
            });
            shot(15, "extra_light_" + lit.name);
        }
    }

    static void hide(boolean hidden) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.hud.isHidden() != hidden) {
            minecraft.gui.hud.toggle();
        }
    }

    static void then(int delay, Runnable action) {
        STEPS.add(new Step(delay, action));
    }

    static void shot(int delay, String name) {
        then(delay, () -> {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.gui.hud.getChat().clearMessages(false);
            Screenshot.grab(minecraft.gameDirectory, "arcfx_" + name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1,
                    message -> LOGGER.info("ARCEFFECTS saved {}", name));
        });
    }

    static void server(String... commands) {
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
