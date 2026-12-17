package com.itmecasey.arceffects.script.modjs;

import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * What a script global needs from the game. {@link ScriptApi} is plain Java; each Minecraft version implements this once, on
 * top of {@code ArcScripts}. Problems the script author can fix are thrown as {@link IllegalArgumentException} with a message
 * written for them; {@link ScriptApi} turns those into a log line.
 */
public interface Backend {
    void define(String owner, String id, Map<String, Object> effect);

    void trigger(String owner, String id, Map<String, Object> trigger);

    boolean removeEffect(String owner, String id);

    boolean removeTrigger(String owner, String id);

    void disableEffect(String owner, String id);

    void disableTrigger(String owner, String id);

    void clear(String owner);

    Set<String> effectIds();

    Set<String> triggerIds();

    Set<String> presetNames();

    /** @return the play's handle, or null if nothing was started for a reason that is not the script's fault */
    ScriptHandle play(PlayRequest request);

    int stopAll(String effectOrNull);

    void listen(String owner, boolean start, Consumer<ScriptEffectEvent> listener);

    /** @param who a player, a player's name or a list of them, or null for everyone, including players who join later */
    void clouds(Object who, String style);

    /**
     * @param kind shake, recoil, fov or flash
     * @param who a player, a player's name, a list of them, or "all"
     */
    void screen(String kind, Object who, float amount, int ticks, int rgb);

    /** Writes one line to the game's log. */
    void log(String message);
}
