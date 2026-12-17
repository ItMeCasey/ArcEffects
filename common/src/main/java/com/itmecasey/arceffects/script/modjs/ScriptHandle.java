package com.itmecasey.arceffects.script.modjs;

import java.util.UUID;
import java.util.function.BooleanSupplier;

/** What {@code ArcEffects.play(...).start()} gives a script back. Safe to keep, and safe to call after the effect is over. */
public final class ScriptHandle {
    /** For a play that did not happen, so a script can still call {@code stop()} on the result. */
    static final ScriptHandle NONE = new ScriptHandle(null, "", () -> false, () -> false);

    private final UUID id;
    private final String effect;
    private final BooleanSupplier running, stop;

    public ScriptHandle(UUID id, String effect, BooleanSupplier running, BooleanSupplier stop) {
        this.id = id;
        this.effect = effect;
        this.running = running;
        this.stop = stop;
    }

    public String getId() {
        return id == null ? "" : id.toString();
    }

    public String getEffect() {
        return effect;
    }

    public boolean running() {
        return running.getAsBoolean();
    }

    /** Ends the effect early. False if it had already ended. */
    public boolean stop() {
        return stop.getAsBoolean();
    }

    @Override
    public String toString() {
        return id == null ? "ArcEffects play (not started)" : "ArcEffects play of " + effect;
    }
}
