package com.itmecasey.arceffects.dev;

import com.itmecasey.arceffects.api.ArcScripts;
import com.itmecasey.arceffects.script.TriggerBuilder;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development only, on a dedicated server: the server half of {@code scripts/scripting_test.py}. The test client asks for the
 * things that have to happen on this side with {@code /arcfxscript <case>}.
 */
public final class ScriptTestServer {
    private static final Logger LOGGER = LoggerFactory.getLogger("ArcEffects");
    private static final Vec3 AT = new Vec3(0.5, -59, 10.5);
    private static int ticks;
    private static final List<String> heard = new ArrayList<>();

    private ScriptTestServer() {
    }

    public static void install() {
        BarelyCoreEvents.commands((dispatcher, access) -> {
            var root = Commands.literal("arcfxscript");
            for (String name : new String[] {"edit", "define", "check", "clear", "quit"}) {
                root.then(Commands.literal(name).executes(context -> {
                    run(context.getSource().getServer(), name);
                    return 1;
                }));
            }
            dispatcher.register(root);
        });
        BarelyCoreEvents.serverTick(server -> {
            if (++ticks == 40) {
                LOGGER.info("SCRIPTTEST server ready, effects {}", ArcScripts.effectIds());
            }
        });
    }

    private static String marker(String color) {
        return "{\"preset\": \"burst\", \"color\": \"" + color + "\", \"life\": 400, \"sound\": \"\"}";
    }

    private static void run(MinecraftServer server, String name) {
        ServerLevel level = server.overworld();
        switch (name) {
            case "edit" -> {
                Path file = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("arcfxtest/data/test/arceffects/effects/layered.json");
                try {
                    Files.writeString(file, Files.readString(file).replace("#ff0000", "#00ff00"));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }
            case "define" -> {
                ArcScripts.onStart("scripttest", event -> heard.add("start " + event.handle().effect()));
                ArcScripts.onEnd("scripttest", event -> heard.add("end " + event.handle().effect() + " " + event.reason()));
                ArcScripts.defineEffect("scripttest", "test:from_api", marker("#0000bb"));
                ArcScripts.defineTrigger("scripttest", "test:from_api", new TriggerBuilder("block_click", "test:from_api").match("block", "minecraft:iron_block"));
                ArcScripts.disableTrigger("scripttest", "test:click_right");
            }
            case "check" -> {
                List<String> failed = new ArrayList<>();
                if (!ArcScripts.hasEffect("test:from_api")) {
                    failed.add("the runtime effect did not survive /reload");
                }
                if (ArcScripts.triggerIds().contains("test:click_right") || !ArcScripts.triggerIds().contains("test:from_api")) {
                    failed.add("the runtime trigger or the disable did not survive /reload");
                }
                ArcScripts.Handle handle = ArcScripts.play(level, "test:from_api", AT, null, null, Map.of("color", "#0000bc"));
                if (handle == null || !handle.running()) {
                    failed.add("play did not return a running handle");
                } else {
                    if (!handle.stop() || handle.running()) {
                        failed.add("handle.stop did not stop it");
                    }
                    if (!heard.contains("start test:from_api") || !heard.contains("end test:from_api STOPPED")) {
                        failed.add("listeners heard " + heard);
                    }
                }
                if (ArcScripts.validateEffect("{\"preset\": \"nope\"}") == null) {
                    failed.add("validateEffect accepted a bad preset");
                }
                if (failed.isEmpty()) {
                    // the client looks for this one as the sign that everything above held
                    ArcScripts.playJson(level, marker("#0000cc"), AT, null, null);
                } else {
                    failed.forEach(problem -> LOGGER.error("SCRIPTTEST server: {}", problem));
                }
            }
            case "clear" -> {
                ArcScripts.clear("scripttest");
                if (!ArcScripts.hasEffect("test:from_api") && ArcScripts.triggerIds().contains("test:click_right")) {
                    ArcScripts.playJson(level, marker("#0000dd"), AT, null, null);
                } else {
                    LOGGER.error("SCRIPTTEST server: clear(owner) left something behind");
                }
                ArcScripts.setClouds(server, "off");
            }
            default -> server.halt(false);
        }
    }
}
