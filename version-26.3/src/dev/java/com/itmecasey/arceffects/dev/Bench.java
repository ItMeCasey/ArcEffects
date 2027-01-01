package com.itmecasey.arceffects.dev;

import static com.itmecasey.arceffects.dev.Gallery.server;
import static com.itmecasey.arceffects.dev.Gallery.then;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arceffects.client.EffectManager;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Development only: frame rate with nothing playing and with a few lasting effects. {@code python scripts/gallery.py bench}. */
final class Bench {
    private static final List<Long> TIMES = new ArrayList<>();
    private static long since;
    private static long lastFrame;
    private static jdk.jfr.Recording recording;

    private Bench() {
    }

    static void plan(int g) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Post.class, event -> {
            long now = System.nanoTime();
            TIMES.add(now - lastFrame);
            lastFrame = now;
        });
        then(5, () -> {
            var options = Minecraft.getInstance().options;
            options.framerateLimit().set(260);
            options.enableVsync().set(false);
            // without this an idle client drops to 30 fps
            options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
            Gallery.hide(false);
            server("time set midnight", "gamemode creative @p", "clear @p", "kill @e[type=!player]",
                    "fill -4 " + g + " 20 4 " + (g + 6) + " 20 minecraft:stone_bricks");
        });
        Supplier<ArcEffects.Builder> lit = () -> motes().light(6);
        phase(g, "warmup", lit);
        phase(g, "empty", null);
        phase(g, "motes light(6)", lit);
        phase(g, "motes light(0)", () -> motes().light(0));
        phase(g, "plasma", () -> ArcEffects.preset("plasma").to(Anchor.at(new Vec3(4.5, g + 1.6, 6))).to(Anchor.at(new Vec3(-4.5, g + 1.6, 6))).life(0).silent());
        phase(g, "outline_storm", () -> {
            server("setblock 0 " + g + " 4 crafting_table");
            return ArcEffects.preset("outline_storm").to(Anchor.at(new Vec3(0, g, 4))).to(Anchor.at(new Vec3(1, g + 1, 5))).life(0).silent();
        });
        phase(g, "dissolve slice", () -> {
            server("setblock 0 " + g + " 4 amethyst_block");
            return ArcEffects.preset("dissolve").to(Anchor.at(new Vec3(0, g, 4))).to(Anchor.at(new Vec3(1, g + 1, 5))).life(600).silent();
        });
        phase(g, "empty again", null);
        look(g);
    }

    /** Stills with time stopped (speed 0) and a fixed seed, to compare before and after a renderer change. */
    private static void look(int g) {
        then(5, () -> {
            EffectManager.clear();
            var options = Minecraft.getInstance().options;
            options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            options.bobView().set(false);
            Gallery.hide(true);
            server("gamemode spectator @p", "gamerule advance_time false", "difficulty peaceful", "kill @e[type=!player]", "time set midnight", "tp @p 0.5 " + g + " 0.5 0 12");
        });
        Vec3 a = new Vec3(2.5, g + 1.5, 5), b = new Vec3(-2.5, g + 1.5, 5);
        still(100, "1_empty", () -> null);
        still(10, "2_repro", () -> motes().light(6));
        still(10, "3_motes", () -> ArcEffects.beam("straight", "motes").color(0x35D6FF).light(6).at(a).at(b).life(0).silent());
        still(10, "4_plasma", () -> ArcEffects.preset("plasma").at(a).at(b).life(0).silent());
        still(10, "5_laser", () -> ArcEffects.preset("laser").at(a).at(b).life(0).silent());
        still(10, "6_rings", () -> ArcEffects.preset("tractor").at(a).at(b).life(0).silent());
        still(10, "7_dome", () -> ArcEffects.preset("dome").at(new Vec3(0.5, g + 1, 7)).life(0).silent());
        still(10, "8_empty", () -> null);
    }

    private static void still(int delay, String name, Supplier<ArcEffects.Builder> effect) {
        then(delay, () -> {
            EffectManager.clear();
            ArcEffects.Builder builder = effect.get();
            if (builder != null) {
                var built = builder.speed(0).message();
                EffectManager.play(new com.itmecasey.arceffects.net.PlayPayload(new java.util.UUID(7, 7), built.spec(), built.anchors()));
            }
        });
        Gallery.shot(50, "bench_" + name);
    }

    private static ArcEffects.Builder motes() {
        var player = Minecraft.getInstance().player;
        return ArcEffects.beam("straight", "motes").color(0x35D6FF).intensity(0.8F).width(0.01F)
                .from(Anchor.on(player, 0.5, 0.7, 0.5)).to(Anchor.on(player, 0.5, 0.7, 0.5)).life(0).silent();
    }

    private static void phase(int g, String name, Supplier<ArcEffects.Builder> effect) {
        then(5, () -> {
            EffectManager.clear();
            server("tp @p 0.5 " + g + " 0.5 0 12");
        });
        then(30, () -> {
            if (effect != null) {
                EffectManager.play(effect.get().message());
            }
        });
        then(160, () -> {
            try {
                recording = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"));
                if (System.getenv("ARCEFFECTS_JFR") != null) {
                    recording.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(2));
                    recording.start();
                }
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            TIMES.clear();
            since = lastFrame = System.nanoTime();
        });
        then(300, () -> {
            double seconds = (System.nanoTime() - since) / 1e9;
            List<Long> sorted = new ArrayList<>(TIMES);
            Collections.sort(sorted);
            int n = sorted.size();
            System.out.printf("ARCEFFECTS-BENCH %-16s fps %6.0f   median %6.2f ms   p99 %6.2f ms%n", name, n / seconds,
                    n == 0 ? 0 : sorted.get(n / 2) / 1e6, n == 0 ? 0 : sorted.get(n * 99 / 100) / 1e6);
            if (System.getenv("ARCEFFECTS_JFR") != null) {
                try {
                    recording.stop();
                    recording.dump(Path.of("bench-" + name.replaceAll("[^a-z0-9]+", "-") + ".jfr").toAbsolutePath());
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
            recording.close();
        });
    }
}
