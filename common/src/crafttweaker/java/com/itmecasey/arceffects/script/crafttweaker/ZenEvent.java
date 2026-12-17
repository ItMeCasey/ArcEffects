package com.itmecasey.arceffects.script.crafttweaker;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import com.itmecasey.arceffects.script.modjs.ScriptEffectEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.openzen.zencode.java.ZenCodeType;

/** What a function given to {@code ArcEffects.on("start" or "end", ...)} is called with. */
@ZenRegister
@ZenCodeType.Name("mods.arceffects.ArcEffectEvent")
public final class ZenEvent {
    private final ScriptEffectEvent event;

    ZenEvent(ScriptEffectEvent event) {
        this.event = event;
    }

    @ZenCodeType.Getter("effect")
    public String effect() {
        return event.getEffect();
    }

    @ZenCodeType.Getter("handle")
    public ZenHandle handle() {
        return new ZenHandle(event.getHandle());
    }

    @ZenCodeType.Getter("hasPlayer")
    public boolean hasPlayer() {
        return event.getPlayer() != null;
    }

    @ZenCodeType.Getter("hasEntity")
    public boolean hasEntity() {
        return event.getEntity() != null;
    }

    @ZenCodeType.Getter("hasTarget")
    public boolean hasTarget() {
        return event.getTarget() != null;
    }

    @ZenCodeType.Getter("player")
    public Player player() {
        return (Player) event.getPlayer();
    }

    @ZenCodeType.Getter("entity")
    public Entity entity() {
        return (Entity) event.getEntity();
    }

    @ZenCodeType.Getter("target")
    public Entity target() {
        return (Entity) event.getTarget();
    }

    @ZenCodeType.Getter("x")
    public double x() {
        return event.getX();
    }

    @ZenCodeType.Getter("y")
    public double y() {
        return event.getY();
    }

    @ZenCodeType.Getter("z")
    public double z() {
        return event.getZ();
    }

    @ZenCodeType.Getter("dimension")
    public String dimension() {
        return event.getDimension();
    }

    @ZenCodeType.Getter("reason")
    public String reason() {
        return event.getReason();
    }
}
