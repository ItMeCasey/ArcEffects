package com.itmecasey.arceffects.server;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.net.PlayPayload;
import com.itmecasey.arceffects.net.StopPayload;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The server's record of effects that last until they are stopped. A one-off effect can be sent and forgotten, but these
 * have to reach players who join or walk into range later, and their end has to reach everyone who was shown them, however
 * far away that player is by then.
 */
public final class Lasting {
    private static final class Entry {
        final ServerLevel level;
        final Entity follows;
        PlayPayload play;
        Vec3 at;
        // by player object, not id: somebody who reconnects is a new object and has to be told again
        final Set<ServerPlayer> shown = Collections.newSetFromMap(new IdentityHashMap<>());

        Entry(ServerLevel level, PlayPayload play, Vec3 at, Entity follows) {
            this.level = level;
            this.play = play;
            this.at = at;
            this.follows = follows;
        }
    }

    private static final Map<UUID, Entry> ENTRIES = new LinkedHashMap<>();
    private static int ticks;

    private Lasting() {
    }

    public static void install() {
        BarelyCoreEvents.serverTick(Lasting::tick);
        BarelyCoreEvents.serverStopping(server -> ENTRIES.clear());
    }

    public static void start(ServerLevel level, PlayPayload play, Vec3 at) {
        Anchor first = play.anchors().get(0);
        Entry entry = new Entry(level, play, at, first.kind() == Anchor.Kind.POINT ? null : level.getEntity(first.entity()));
        ENTRIES.put(play.id(), entry);
        show(entry);
    }

    /** Replaces a lasting effect in place. False if there is none with this id. */
    public static boolean update(PlayPayload play) {
        Entry entry = ENTRIES.get(play.id());
        if (entry == null) {
            return false;
        }
        entry.play = play;
        entry.shown.forEach(player -> BarelyCorePayloads.sendToPlayer(player, play));
        if (play.spec().life() > 0) {
            // it has been given an end, so the clients will finish it by themselves
            ENTRIES.remove(play.id());
        }
        return true;
    }

    /** Ends a lasting effect for everyone who was shown it. False if there is none with this id. */
    public static boolean stop(UUID id) {
        Entry entry = ENTRIES.remove(id);
        if (entry == null) {
            return false;
        }
        end(entry);
        return true;
    }

    /** Whether an effect with this id is still lasting. */
    public static boolean has(UUID id) {
        return ENTRIES.containsKey(id);
    }

    private static void end(Entry entry) {
        StopPayload stop = new StopPayload(entry.play.id());
        entry.shown.forEach(player -> BarelyCorePayloads.sendToPlayer(player, stop));
    }

    private static void show(Entry entry) {
        double range = entry.level.getServer().getPlayerList().getViewDistance() * 16.0;
        for (ServerPlayer player : entry.level.players()) {
            if (!entry.shown.contains(player) && player.position().distanceToSqr(entry.at) <= range * range) {
                entry.shown.add(player);
                BarelyCorePayloads.sendToPlayer(player, entry.play);
            }
        }
    }

    private static void tick(MinecraftServer server) {
        if (++ticks % 10 != 0 || ENTRIES.isEmpty()) {
            return;
        }
        for (Iterator<Entry> it = ENTRIES.values().iterator(); it.hasNext();) {
            Entry entry = it.next();
            if (entry.follows != null) {
                Entity.RemovalReason gone = entry.follows.getRemovalReason();
                if (gone != null && gone.shouldDestroy()) {
                    end(entry);
                    it.remove();
                    continue;
                }
                entry.at = entry.follows.position();
            }
            // players who left this world, or the server, have dropped the effect on their side
            entry.shown.removeIf(player -> player.hasDisconnected() || player.level() != entry.level);
            show(entry);
        }
    }
}
