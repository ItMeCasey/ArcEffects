package com.itmecasey.arceffects.script.crafttweaker;

import com.blamejared.crafttweaker.api.plugin.CraftTweakerPlugin;
import com.blamejared.crafttweaker.api.plugin.ICraftTweakerPlugin;
import com.blamejared.crafttweaker.api.plugin.IListenerRegistrationHandler;
import com.blamejared.crafttweaker.api.zencode.scriptrun.ScriptRunConfiguration;

/**
 * Found by CraftTweaker through its annotation. Nothing else in the mod refers to this package, so none of it loads when
 * CraftTweaker is not installed.
 */
@CraftTweakerPlugin("arceffects:crafttweaker")
public final class ArcEffectsCraftTweakerPlugin implements ICraftTweakerPlugin {
    @Override
    public void registerListeners(IListenerRegistrationHandler handler) {
        handler.onExecuteRun(run -> {
            if (run.runKind() == ScriptRunConfiguration.RunKind.EXECUTE) {
                ZenBridge.begin(run.loader().name());
            }
        });
    }
}
