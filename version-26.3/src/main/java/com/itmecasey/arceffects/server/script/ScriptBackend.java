package com.itmecasey.arceffects.server.script;

import com.itmecasey.arceffects.api.ArcScripts;
import com.itmecasey.arceffects.api.ScreenEffects;
import com.itmecasey.arceffects.core.Catalog;
import com.itmecasey.arceffects.script.EffectDef;
import com.itmecasey.arceffects.script.Layer;
import com.itmecasey.arceffects.script.Overrides;
import com.itmecasey.arceffects.script.modjs.Backend;
import com.itmecasey.arceffects.script.modjs.PlayRequest;
import com.itmecasey.arceffects.script.modjs.ScriptEffectEvent;
import com.itmecasey.arceffects.script.modjs.ScriptHandle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The game's side of the script global ({@code com.itmecasey.arceffects.script.modjs}), for this Minecraft version. */
public final class ScriptBackend implements Backend {
    @Override
    public void define(String owner, String id, Map<String, Object> effect) {
        ArcScripts.defineEffect(owner, id, effect);
    }

    @Override
    public void trigger(String owner, String id, Map<String, Object> trigger) {
        ArcScripts.defineTrigger(owner, id, trigger);
    }

    @Override
    public boolean removeEffect(String owner, String id) {
        return ArcScripts.removeEffect(owner, id);
    }

    @Override
    public boolean removeTrigger(String owner, String id) {
        return ArcScripts.removeTrigger(owner, id);
    }

    @Override
    public void disableEffect(String owner, String id) {
        ArcScripts.disableEffect(owner, id);
    }

    @Override
    public void disableTrigger(String owner, String id) {
        ArcScripts.disableTrigger(owner, id);
    }

    @Override
    public void clear(String owner) {
        ArcScripts.clear(owner);
    }

    @Override
    public Set<String> effectIds() {
        return ArcScripts.effectIds();
    }

    @Override
    public Set<String> triggerIds() {
        return ArcScripts.triggerIds();
    }

    @Override
    public Set<String> presetNames() {
        return new TreeSet<>(Catalog.presets().keySet());
    }

    @Override
    public int stopAll(String effect) {
        server();
        return ScriptRuntime.stopAll(effect);
    }

    @Override
    public void listen(String owner, boolean start, Consumer<ScriptEffectEvent> listener) {
        ScriptRuntime.listen(owner, start, event -> listener.accept(new ScriptEffectEvent(handle(event.handle().id(), event.handle().effect()),
                event.source() instanceof Player player ? player : null, event.source(), event.target(),
                event.origin().x, event.origin().y, event.origin().z, event.level().dimension().identifier().toString(),
                event.reason() == null ? "" : event.reason() == ArcScripts.EndReason.STOPPED ? "stopped" : "finished")));
    }

    private static ScriptHandle handle(UUID id, String effect) {
        return new ScriptHandle(id, effect, () -> ScriptRuntime.running(id), () -> ScriptRuntime.stop(id));
    }

    @Override
    public ScriptHandle play(PlayRequest request) {
        Object at = place(request.at()), from = place(request.from()), to = place(request.to());
        for (Object given : new Object[] {at, from, to}) {
            // an event that fires on both sides reaches the script with the client's copy of the player too
            if (given instanceof Entity entity && entity.level().isClientSide()) {
                return null;
            }
        }
        MinecraftServer server = server();
        Entity source = from instanceof Entity entity ? entity : at instanceof Entity entity ? entity : null;
        Entity target = to instanceof Entity entity ? entity : null;
        Vec3 start = from instanceof Vec3 point ? point : null;
        ServerLevel level = level(server, request.dimension(), source != null ? source : target);

        Vec3 origin;
        if (to != null) {
            origin = position(to);
        } else if (request.look() != null) {
            if (source == null) {
                throw new IllegalArgumentException("toLook() needs somebody to do the looking: add .at(player) or .from(player)");
            }
            HitResult look = Triggers.look(source, request.look());
            origin = look.getLocation();
            if (look instanceof EntityHitResult hit) {
                target = hit.getEntity();
            }
        } else if (at != null) {
            origin = position(at);
        } else if (from != null) {
            origin = position(from);
        } else {
            throw new IllegalArgumentException("say where to play it: .at(player), .at(x, y, z) or .from(player).to(x, y, z)");
        }

        String id;
        EffectDef def;
        if (request.effect() instanceof String name) {
            id = name;
            def = ScriptRuntime.EFFECTS.get(name);
            if (def == null && Catalog.presets().containsKey(name)) {
                id = "arceffects:" + name;
                Map<String, Object> layer = new LinkedHashMap<>();
                layer.put("preset", name);
                if (Layer.beamLike(name)) {
                    if (source == null && start == null) {
                        throw new IllegalArgumentException("'" + name + "' goes from one point to another: give it a start with .from(player) or .from(x, y, z)");
                    }
                    if (target != null) {
                        layer.put("to", "target");
                    }
                }
                def = EffectDef.of(layer);
            }
            if (def == null) {
                throw new IllegalArgumentException(name.contains(":")
                        ? "there is no effect called '" + name + "'. Define it with ArcEffects.define, or check the spelling against /arcfx list"
                        : "there is no preset called '" + name + "'. The presets are " + String.join(", ", presetNames()));
            }
        } else {
            id = "arceffects:inline";
            def = EffectDef.of(request.effect());
        }
        UUID handle = ScriptRuntime.play(id, def, level, origin, start, source, target, Overrides.of(request.overrides()));
        if (handle == null) {
            throw new IllegalArgumentException("too many effects are playing already (the limit is " + ScriptRuntime.MAX_RUNNING + "), so this one was not started");
        }
        return handle(handle, id);
    }

    /** A Vec3 or an Entity, from whatever a script can reasonably pass as a place. Null stays null. */
    private static Object place(Object given) {
        if (given == null || given instanceof Entity || given instanceof Vec3) {
            return given;
        }
        if (given instanceof double[] xyz) {
            return new Vec3(xyz[0], xyz[1], xyz[2]);
        }
        if (given instanceof Vec3i block) {
            return Vec3.atCenterOf(block);
        }
        if (given instanceof String name) {
            return named(name);
        }
        throw new IllegalArgumentException("a " + given.getClass().getSimpleName()
                + " is not a place. Give a player, an entity, a position like {x: 0, y: 64, z: 0}, or three numbers");
    }

    private static Vec3 position(Object place) {
        return place instanceof Entity entity ? entity.position() : (Vec3) place;
    }

    private static MinecraftServer server() {
        MinecraftServer server = ScriptRuntime.server();
        if (server == null) {
            throw new IllegalArgumentException("there is no world running yet. Put this inside an event, such as ItemEvents.rightClicked");
        }
        if (!server.isSameThread()) {
            throw new IllegalArgumentException("this can only be done while the server is running your event. Put it inside an event, such as ItemEvents.rightClicked");
        }
        return server;
    }

    private static ServerLevel level(MinecraftServer server, String dimension, Entity entity) {
        if (dimension != null) {
            for (ServerLevel level : server.getAllLevels()) {
                if (level.dimension().identifier().toString().equals(dimension)) {
                    return level;
                }
            }
            throw new IllegalArgumentException("there is no dimension called '" + dimension + "'");
        }
        return entity != null && entity.level() instanceof ServerLevel level ? level : server.overworld();
    }

    private static ServerPlayer named(String name) {
        ServerPlayer player = server().getPlayerList().getPlayerByName(name);
        if (player == null) {
            throw new IllegalArgumentException("there is no player called '" + name + "' online");
        }
        return player;
    }

    private static List<ServerPlayer> players(Object who) {
        List<ServerPlayer> out = new ArrayList<>();
        if ("all".equals(who)) {
            out.addAll(server().getPlayerList().getPlayers());
        } else if (who instanceof String name) {
            out.add(named(name));
        } else if (who instanceof ServerPlayer player) {
            out.add(player);
        } else if (who instanceof Iterable<?> list) {
            for (Object one : list) {
                out.addAll(players(one));
            }
        } else if (!(who instanceof Player)) {
            // (a client's copy of a player is left out without a word, as in play)
            throw new IllegalArgumentException("that is not a player. Give a player, a player's name or 'all'");
        }
        return out;
    }

    @Override
    public void clouds(Object who, String style) {
        if (who == null) {
            ArcScripts.setClouds(server(), style);
            return;
        }
        for (ServerPlayer player : players(who)) {
            ArcScripts.setClouds(player, style);
        }
    }

    @Override
    public void screen(String kind, Object who, float amount, int ticks, int rgb) {
        for (ServerPlayer player : players(who)) {
            switch (kind) {
                case "shake" -> ScreenEffects.shake(player, amount, ticks);
                case "recoil" -> ScreenEffects.recoil(player, amount, ticks);
                case "fov" -> ScreenEffects.fovKick(player, amount, ticks);
                default -> ScreenEffects.flash(player, rgb, amount, ticks);
            }
        }
    }

    @Override
    public void log(String message) {
        ScriptRuntime.LOGGER.error("{}", message);
    }
}
