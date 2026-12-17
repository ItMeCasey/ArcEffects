package com.itmecasey.arceffects.script.modjs;

/** What a function given to {@code ArcEffects.on('start' or 'end', ...)} is called with. */
public final class ScriptEffectEvent {
    private final ScriptHandle handle;
    private final Object player, entity, target;
    private final double x, y, z;
    private final String dimension, reason;

    /**
     * @param player the player who caused the effect, or null
     * @param entity whatever caused the effect, player or not, or null
     * @param target the entity it was aimed at, or null
     * @param reason "finished" or "stopped"; "" in a start event
     */
    public ScriptEffectEvent(ScriptHandle handle, Object player, Object entity, Object target, double x, double y, double z,
                             String dimension, String reason) {
        this.handle = handle;
        this.player = player;
        this.entity = entity;
        this.target = target;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dimension = dimension;
        this.reason = reason;
    }

    public ScriptHandle getHandle() {
        return handle;
    }

    public String getEffect() {
        return handle.getEffect();
    }

    public Object getPlayer() {
        return player;
    }

    public Object getEntity() {
        return entity;
    }

    public Object getTarget() {
        return target;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getZ() {
        return z;
    }

    public String getDimension() {
        return dimension;
    }

    public String getReason() {
        return reason;
    }
}
