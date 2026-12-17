package com.itmecasey.arceffects.server.script;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcScripts;
import com.itmecasey.arceffects.net.PlayPayload;
import com.itmecasey.arceffects.net.StopPayload;
import com.itmecasey.arceffects.script.Definitions;
import com.itmecasey.arceffects.script.EffectDef;
import com.itmecasey.arceffects.script.Overrides;
import com.itmecasey.arceffects.script.Problem;
import com.itmecasey.arceffects.script.Timeline;
import com.itmecasey.arceffects.script.TriggerDef;
import com.itmecasey.arceffects.server.Lasting;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Authored effects on the server: the definitions, and the ones that are playing right now. Other mods and scripts come in
 * through {@link ArcScripts}; this is not API. Everything here runs on the server thread.
 */
public final class ScriptRuntime {
    static final Logger LOGGER = LoggerFactory.getLogger("ArcEffects");
    static final int MAX_RUNNING = 512;
    private static final int MAX_FILE_CHARS = 262_144;
    public static final String EFFECT_FOLDER = "arceffects/effects", TRIGGER_FOLDER = "arceffects/triggers";

    public static final Definitions<EffectDef> EFFECTS = new Definitions<>();
    public static final Definitions<TriggerDef> TRIGGERS = new Definitions<>();

    private record Listener(String owner, boolean start, Consumer<ArcScripts.EffectEvent> call) {
    }

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    /** One effect that has been played and has not ended. */
    static final class Running {
        final UUID handle = UUID.randomUUID();
        final String id;
        final EffectDef def;
        final ServerLevel level;
        final Vec3 origin;
        /** Where {@code self} and {@code hand} are when no entity caused the effect, or null for the origin. */
        final Vec3 start;
        final Entity source, target;
        final Overrides overrides;
        final Timeline.Cursor cursor;
        final int duration;
        final boolean lasting;
        /** What has been sent to clients, and roughly where, so it can be taken back. */
        final Map<UUID, Vec3> sent = new LinkedHashMap<>();
        final List<UUID> endless = new ArrayList<>();
        int age;

        Running(String id, EffectDef def, ServerLevel level, Vec3 origin, Vec3 start, Entity source, Entity target, Overrides overrides) {
            this.start = start;
            this.id = id;
            this.def = def;
            this.level = level;
            this.origin = origin;
            this.source = source;
            this.target = target;
            this.overrides = overrides;
            cursor = def.timeline().cursor();
            duration = def.timeline().duration(overrides);
            lasting = def.timeline().lasting(overrides);
        }
    }

    private static final Map<UUID, Running> RUNNING = new LinkedHashMap<>();
    private static ResourceManager loadedFrom;
    private static MinecraftServer server;

    /** The server that is running, or null. */
    static MinecraftServer server() {
        return server;
    }

    private ScriptRuntime() {
    }

    public static void install() {
        ScriptConfig.install();
        BarelyCoreEvents.commands((dispatcher, access) -> ArcFxCommand.register(dispatcher));
        BarelyCoreEvents.serverStarted(started -> {
            server = started;
            load(started);
        });
        BarelyCoreEvents.serverTick(ScriptRuntime::tick);
        BarelyCoreEvents.serverStopping(stopping -> {
            server = null;
            RUNNING.clear();
            loadedFrom = null;
            EFFECTS.files(Map.of());
            TRIGGERS.files(Map.of());
            Triggers.reset();
            ScriptClouds.reset();
        });
        BarelyCoreEvents.playerJoin(ScriptClouds::joined);
    }

    /** What a pass over the datapack files found. */
    record Loaded(Map<String, EffectDef> effects, Map<String, TriggerDef> triggers, List<String> problems) {
    }

    static Loaded read(MinecraftServer server) {
        ResourceManager resources = server.getResourceManager();
        List<String> problems = new ArrayList<>();
        Map<String, EffectDef> effects = folder(resources, EFFECT_FOLDER, EffectDef::parse, problems);
        Map<String, TriggerDef> triggers = folder(resources, TRIGGER_FOLDER, TriggerDef::parse, problems);
        return new Loaded(effects, triggers, problems);
    }

    private static <T> Map<String, T> folder(ResourceManager resources, String folder, Function<String, T> parse, List<String> problems) {
        Map<String, T> out = new HashMap<>();
        Map<ResourceLocation, Resource> files = resources.listResources(folder, id -> id.getPath().endsWith(".json"));
        for (Map.Entry<ResourceLocation, Resource> file : files.entrySet()) {
            ResourceLocation at = file.getKey();
            String name = at.getPath().substring(folder.length() + 1, at.getPath().length() - ".json".length());
            String where = "data/" + at.getNamespace() + "/" + at.getPath();
            try (Reader reader = file.getValue().openAsReader()) {
                StringBuilder text = new StringBuilder();
                char[] chunk = new char[4096];
                for (int n; (n = reader.read(chunk)) >= 0;) {
                    text.append(chunk, 0, n);
                    if (text.length() > MAX_FILE_CHARS) {
                        throw new Problem("$", "the file is larger than " + MAX_FILE_CHARS / 1024 + " KB");
                    }
                }
                out.put(at.getNamespace() + ":" + name, parse.apply(text.toString()));
            } catch (Problem p) {
                problems.add(where + " at " + p.path() + ": " + p.problem());
            } catch (IOException | RuntimeException e) {
                problems.add(where + " at $: could not be read: " + e);
            }
        }
        return out;
    }

    static void load(MinecraftServer server) {
        loadedFrom = server.getResourceManager();
        Loaded loaded = read(server);
        for (String problem : loaded.problems()) {
            LOGGER.error("Arc Effects skipped {}", problem);
        }
        EFFECTS.files(loaded.effects());
        TRIGGERS.files(loaded.triggers());
        if (!loaded.effects().isEmpty() || !loaded.triggers().isEmpty()) {
            LOGGER.info("Arc Effects loaded {} effects and {} triggers from datapacks", loaded.effects().size(), loaded.triggers().size());
        }
    }

    private static void tick(MinecraftServer server) {
        // /reload swaps the server's resource manager for a new one, on every loader
        if (server.getResourceManager() != loadedFrom) {
            load(server);
        }
        for (Running running : List.copyOf(RUNNING.values())) {
            if (!RUNNING.containsKey(running.handle)) {
                continue;
            }
            running.age++;
            advance(running);
            if (!running.cursor.finished()) {
                continue;
            }
            if (running.lasting) {
                // its endless parts end by themselves when the entity they are on is gone
                if (running.age % 10 == 0 && running.endless.stream().noneMatch(Lasting::has) && running.age >= running.duration) {
                    end(running, ArcScripts.EndReason.FINISHED);
                }
            } else if (running.age >= running.duration) {
                end(running, ArcScripts.EndReason.FINISHED);
            }
        }
        Triggers.tick(server);
    }

    /** Starts an effect. Returns its handle, or null if too many are playing already. */
    public static UUID play(String id, EffectDef def, ServerLevel level, Vec3 origin, Entity source, Entity target, Overrides overrides) {
        return play(id, def, level, origin, null, source, target, overrides);
    }

    /** As above, with a point for {@code self} and {@code hand} to be at when there is no source entity. */
    public static UUID play(String id, EffectDef def, ServerLevel level, Vec3 origin, Vec3 start, Entity source, Entity target, Overrides overrides) {
        if (RUNNING.size() >= MAX_RUNNING || !finite(origin) || (start != null && !finite(start))) {
            return null;
        }
        Running running = new Running(id, def, level, origin, start, source, target, overrides);
        RUNNING.put(running.handle, running);
        notify(running, true, null);
        advance(running);
        return running.handle;
    }

    private static boolean finite(Vec3 v) {
        return v != null && Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z);
    }

    private static void advance(Running running) {
        // copied: a listener or a layer may stop this effect or start others
        for (Timeline.Step step : List.copyOf(running.cursor.due(running.age))) {
            if (!RUNNING.containsKey(running.handle)) {
                return;
            }
            try {
                Steps.run(running, step.layer());
            } catch (RuntimeException e) {
                LOGGER.error("Arc Effects stopped {}: a layer failed", running.id, e);
                stop(running.handle);
                return;
            }
        }
    }

    static void send(Running running, com.itmecasey.arceffects.core.Spec spec, List<Anchor> anchors, Vec3 where) {
        PlayPayload payload = new PlayPayload(UUID.randomUUID(), spec, anchors);
        running.sent.put(payload.id(), where);
        if (spec.life() <= 0) {
            running.endless.add(payload.id());
            Lasting.start(running.level, payload, where);
        } else {
            BarelyCorePayloads.sendToTracking(running.level, BlockPos.containing(where), payload);
        }
    }

    public static boolean running(UUID handle) {
        return RUNNING.containsKey(handle);
    }

    public static List<ArcScripts.Handle> handles() {
        List<ArcScripts.Handle> out = new ArrayList<>();
        RUNNING.values().forEach(running -> out.add(new ArcScripts.Handle(running.handle, running.id)));
        return out;
    }

    /** Ends an effect early: what it has put on screen fades out and the rest of its layers never run. */
    public static boolean stop(UUID handle) {
        Running running = RUNNING.get(handle);
        if (running == null) {
            return false;
        }
        running.sent.forEach((id, where) -> {
            if (!Lasting.stop(id)) {
                BarelyCorePayloads.sendToTracking(running.level, BlockPos.containing(where), new StopPayload(id));
            }
        });
        end(running, ArcScripts.EndReason.STOPPED);
        return true;
    }

    public static int stopAll(String id) {
        int n = 0;
        for (Running running : List.copyOf(RUNNING.values())) {
            if ((id == null || running.id.equals(id)) && stop(running.handle)) {
                n++;
            }
        }
        return n;
    }

    private static void end(Running running, ArcScripts.EndReason reason) {
        if (RUNNING.remove(running.handle) != null) {
            notify(running, false, reason);
        }
    }

    public static Runnable listen(String owner, boolean start, Consumer<ArcScripts.EffectEvent> call) {
        Listener listener = new Listener(owner, start, call);
        LISTENERS.add(listener);
        return () -> LISTENERS.remove(listener);
    }

    public static void dropListeners(String owner) {
        LISTENERS.removeIf(listener -> listener.owner.equals(owner));
    }

    private static void notify(Running running, boolean start, ArcScripts.EndReason reason) {
        if (LISTENERS.isEmpty()) {
            return;
        }
        ArcScripts.EffectEvent event = new ArcScripts.EffectEvent(new ArcScripts.Handle(running.handle, running.id), running.level,
                running.origin, running.source, running.target, reason);
        for (Listener listener : LISTENERS) {
            if (listener.start == start) {
                try {
                    listener.call.accept(event);
                } catch (RuntimeException e) {
                    LOGGER.error("Arc Effects: a listener of {} failed for {}", listener.owner, running.id, e);
                }
            }
        }
    }
}
