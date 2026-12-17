package com.itmecasey.arceffects.script.crafttweaker;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import com.itmecasey.arceffects.script.modjs.ScriptHandle;
import org.openzen.zencode.java.ZenCodeType;

/** What {@code ArcEffects.play(...).start()} gives a script back. Safe to keep, and safe to call after the effect is over. */
@ZenRegister
@ZenCodeType.Name("mods.arceffects.ArcEffectHandle")
public final class ZenHandle {
    final ScriptHandle handle;

    ZenHandle(ScriptHandle handle) {
        this.handle = handle;
    }

    @ZenCodeType.Getter("id")
    public String id() {
        return handle.getId();
    }

    @ZenCodeType.Getter("effect")
    public String effect() {
        return handle.getEffect();
    }

    @ZenCodeType.Method
    public boolean running() {
        return handle.running();
    }

    @ZenCodeType.Method
    public boolean stop() {
        return handle.stop();
    }
}
