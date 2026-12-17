package com.itmecasey.arceffects.api;

import com.itmecasey.arceffects.script.EffectBuilder;
import com.itmecasey.arceffects.script.EffectDef;
import com.itmecasey.arceffects.script.Overrides;
import com.itmecasey.arceffects.script.Problem;
import com.itmecasey.arceffects.script.TriggerBuilder;
import com.itmecasey.arceffects.script.TriggerDef;
import com.itmecasey.arceffects.server.script.ScriptClouds;
import com.itmecasey.arceffects.server.script.ScriptRuntime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Authored effects at runtime: play them by id, define them and their triggers from scripts or other mods, and hear when
 * they start and end. The JSON is the same as a datapack's {@code arceffects/effects} and {@code arceffects/triggers} files
 * (see docs/effects.md). Call on the server thread.
 *
 * <p>Definitions and listeners belong to an <em>owner</em>, usually a mod id such as {@code "kubejs"}. They are not touched by
 * {@code /reload} and stay until that owner takes them back. A script engine that runs its scripts again on reload calls
 * {@link #clear} with its owner first and then defines everything again.
 *
 * <pre>{@code
 * ArcScripts.defineEffect("mypack", "mypack:spark", "{\"preset\": \"burst\", \"color\": \"#40ff90\"}");
 * ArcScripts.Handle handle = ArcScripts.play(level, "mypack:spark", pos);
 * handle.stop();
 * }</pre>
 */
public final class ArcScripts {
    private ArcScripts() {
    }

    /** One play of an effect. It stops being {@link #running} when the effect finishes or is stopped. */
    public record Handle(UUID id, String effect) {
        public boolean running() {
            return ScriptRuntime.running(id);
        }

        /** Fades out what is on screen and cancels the layers that have not run yet. False if it had already ended. */
        public boolean stop() {
            return ScriptRuntime.stop(id);
        }
    }

    public enum EndReason { FINISHED, STOPPED }

    /**
     * @param source the entity that caused the effect, or null
     * @param target the entity it was aimed at, or null
     * @param reason why it ended; null in a start event
     */
    public record EffectEvent(Handle handle, ServerLevel level, Vec3 origin, Entity source, Entity target, EndReason reason) {
    }

    // playing

    public static Handle play(ServerLevel level, String effect, Vec3 at) {
        return play(level, effect, at, null, null, null);
    }

    /**
     * Plays a defined effect.
     *
     * @param at the effect's origin
     * @param source what {@code self} and {@code hand} mean in the effect, or null
     * @param target what {@code target} means in the effect, or null
     * @param overrides changes to every visual layer for this play, or null: color ("#rrggbb" or a number), width, radius,
     *                  intensity, speed, count, life, light, scale
     * @return the play's handle, or null if too many effects are already playing
     * @throws IllegalArgumentException if there is no effect with this id or an override is wrong
     */
    public static Handle play(ServerLevel level, String effect, Vec3 at, Entity source, Entity target, Map<String, ?> overrides) {
        EffectDef def = ScriptRuntime.EFFECTS.get(effect);
        if (def == null) {
            throw new IllegalArgumentException("No Arc Effects effect called " + effect);
        }
        return handle(ScriptRuntime.play(effect, def, level, at, source, target, Overrides.of(overrides)), effect);
    }

    /** Plays an effect from JSON without defining it. Throws {@link Problem} if the JSON is wrong. */
    public static Handle playJson(ServerLevel level, String json, Vec3 at, Entity source, Entity target) {
        String id = "arceffects:inline";
        return handle(ScriptRuntime.play(id, EffectDef.parse(json), level, at, source, target, Overrides.NONE), id);
    }

    private static Handle handle(UUID id, String effect) {
        return id == null ? null : new Handle(id, effect);
    }

    public static boolean stop(UUID handle) {
        return ScriptRuntime.stop(handle);
    }

    /** Stops every authored effect that is playing, and says how many there were. */
    public static int stopAll() {
        return ScriptRuntime.stopAll(null);
    }

    /** Stops every play of one effect id. */
    public static int stopAll(String effect) {
        return ScriptRuntime.stopAll(effect);
    }

    public static List<Handle> running() {
        return ScriptRuntime.handles();
    }

    // effects

    /** Defines or replaces an effect. Throws {@link Problem} if the JSON is wrong, and defines nothing then. */
    public static void defineEffect(String owner, String id, String json) {
        ScriptRuntime.EFFECTS.define(owner, id, EffectDef.parse(json));
    }

    /** As above, from maps, lists, strings, numbers and booleans shaped like the JSON. */
    public static void defineEffect(String owner, String id, Map<String, ?> definition) {
        ScriptRuntime.EFFECTS.define(owner, id, EffectDef.of(definition));
    }

    public static void defineEffect(String owner, String id, EffectBuilder builder) {
        ScriptRuntime.EFFECTS.define(owner, id, builder.build());
    }

    /** Takes back what this owner defined or disabled under this id; a datapack's effect with the id comes back. */
    public static boolean removeEffect(String owner, String id) {
        return ScriptRuntime.EFFECTS.remove(owner, id);
    }

    /** Switches an effect off, including one from a datapack. {@link #removeEffect} with the same owner undoes it. */
    public static void disableEffect(String owner, String id) {
        ScriptRuntime.EFFECTS.disable(owner, id);
    }

    public static boolean hasEffect(String id) {
        return ScriptRuntime.EFFECTS.get(id) != null;
    }

    public static Set<String> effectIds() {
        return ScriptRuntime.EFFECTS.ids();
    }

    // triggers

    /** Defines or replaces a trigger. Throws {@link Problem} if the JSON is wrong, and defines nothing then. */
    public static void defineTrigger(String owner, String id, String json) {
        ScriptRuntime.TRIGGERS.define(owner, id, TriggerDef.parse(json));
    }

    public static void defineTrigger(String owner, String id, Map<String, ?> definition) {
        ScriptRuntime.TRIGGERS.define(owner, id, TriggerDef.of(definition));
    }

    public static void defineTrigger(String owner, String id, TriggerBuilder builder) {
        ScriptRuntime.TRIGGERS.define(owner, id, builder.build());
    }

    public static boolean removeTrigger(String owner, String id) {
        return ScriptRuntime.TRIGGERS.remove(owner, id);
    }

    /** Switches a trigger off, including one from a datapack. {@link #removeTrigger} with the same owner undoes it. */
    public static void disableTrigger(String owner, String id) {
        ScriptRuntime.TRIGGERS.disable(owner, id);
    }

    public static Set<String> triggerIds() {
        return ScriptRuntime.TRIGGERS.ids();
    }

    /** Takes back every effect, trigger, disable and listener of this owner. */
    public static void clear(String owner) {
        ScriptRuntime.EFFECTS.clear(owner);
        ScriptRuntime.TRIGGERS.clear(owner);
        ScriptRuntime.dropListeners(owner);
    }

    // checking

    /** What is wrong with this effect JSON, as "path: problem", or null if nothing is. */
    public static String validateEffect(String json) {
        try {
            EffectDef.parse(json);
            return null;
        } catch (Problem problem) {
            return problem.getMessage();
        }
    }

    /** What is wrong with this trigger JSON, as "path: problem", or null if nothing is. */
    public static String validateTrigger(String json) {
        try {
            TriggerDef.parse(json);
            return null;
        } catch (Problem problem) {
            return problem.getMessage();
        }
    }

    // listening

    /** Calls back whenever an authored effect starts. Run the result, or {@link #clear} the owner, to stop listening. */
    public static Runnable onStart(String owner, Consumer<EffectEvent> listener) {
        return ScriptRuntime.listen(owner, true, listener);
    }

    /** Calls back whenever an authored effect ends, with the reason. */
    public static Runnable onEnd(String owner, Consumer<EffectEvent> listener) {
        return ScriptRuntime.listen(owner, false, listener);
    }

    // clouds

    /** Shows one player generated clouds in this style ({@code fluffy, overcast, storm, sunset, swirl}), or {@code off}. */
    public static void setClouds(ServerPlayer player, String style) {
        ScriptClouds.send(player, style);
    }

    /** Shows everyone on the server generated clouds in this style, including players who join later, or {@code off}. */
    public static void setClouds(MinecraftServer server, String style) {
        ScriptClouds.all(server, style);
    }
}
