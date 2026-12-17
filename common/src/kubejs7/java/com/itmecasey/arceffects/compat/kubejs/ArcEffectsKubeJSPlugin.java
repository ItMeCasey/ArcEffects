package com.itmecasey.arceffects.compat.kubejs;

import com.itmecasey.arceffects.script.kubejs.KubeJsBridge;
import com.itmecasey.arceffects.server.script.ScriptBackend;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptManager;
import dev.latvian.mods.kubejs.script.ScriptType;

/** Loaded by KubeJS 7 and 8 (Minecraft 1.21.1 and 26.1.2) from {@code kubejs.plugins.txt}, and by nothing else. */
public class ArcEffectsKubeJSPlugin implements KubeJSPlugin {
    @Override
    public void beforeScriptsLoaded(ScriptManager manager) {
        KubeJsBridge.reloading(new ScriptBackend(), manager.scriptType.name());
    }

    @Override
    public void registerBindings(BindingRegistry registry) {
        ScriptType type = registry.type();
        KubeJsBridge.bind(new ScriptBackend(), type.name(), registry.context(), registry::add, line -> type.console.error(line));
    }
}
