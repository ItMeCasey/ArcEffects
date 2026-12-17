package com.itmecasey.arceffects.compat.kubejs;

import com.itmecasey.arceffects.script.kubejs.KubeJsBridge;
import com.itmecasey.arceffects.server.script.ScriptBackend;
import dev.latvian.mods.kubejs.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingsEvent;
import dev.latvian.mods.kubejs.script.ScriptType;

/** Loaded by KubeJS 6 (Minecraft 1.20.1) from {@code kubejs.plugins.txt}, and by nothing else. */
public class ArcEffectsKubeJSPlugin extends KubeJSPlugin {
    @Override
    public void registerBindings(BindingsEvent event) {
        ScriptType type = event.getType();
        // KubeJS 6 builds the bindings once for every run of the scripts
        KubeJsBridge.reloading(new ScriptBackend(), type.name());
        KubeJsBridge.bind(new ScriptBackend(), type.name(), event.manager.context, event::add, line -> type.console.error(line));
    }
}
