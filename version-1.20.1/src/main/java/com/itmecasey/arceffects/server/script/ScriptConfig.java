package com.itmecasey.arceffects.server.script;

import com.itmecasey.arceffects.ArcEffectsMod;
import com.itmecasey.barelycore.api.config.BarelyCoreConfigs;
import java.util.function.Supplier;

/** What authored effects are allowed to do on this server. */
final class ScriptConfig {
    private static Supplier<Boolean> gameplay, blockBreaking;

    private ScriptConfig() {
    }

    static void install() {
        BarelyCoreConfigs.Builder config = BarelyCoreConfigs.builder(ArcEffectsMod.MODID, BarelyCoreConfigs.Side.LOCAL, "arceffects-scripting.toml");
        gameplay = config.comment("Whether effects from datapacks and scripts may damage, heal, set on fire, knock back and give status effects")
                .define("allowGameplayActions", true);
        blockBreaking = config.comment("Whether effects from datapacks and scripts may break blocks with a break_blocks layer")
                .define("allowBlockBreaking", false);
        config.register();
    }

    static boolean gameplay() {
        return gameplay.get();
    }

    static boolean blockBreaking() {
        return blockBreaking.get();
    }
}
