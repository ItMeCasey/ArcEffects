package com.itmecasey.arceffects.neoforge;

import com.itmecasey.arceffects.ArcEffectsMod;
import net.neoforged.fml.common.Mod;

/** NeoForge entry point. */
@Mod(ArcEffectsMod.MODID)
public final class NeoForgeArcEffects {
    public NeoForgeArcEffects() {
        ArcEffectsMod.init();
        ArcEffectsMod.dev(net.neoforged.fml.loading.FMLEnvironment.getDist().isClient());
    }
}
