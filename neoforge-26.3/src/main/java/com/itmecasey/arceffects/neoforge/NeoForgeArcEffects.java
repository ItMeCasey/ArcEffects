package com.itmecasey.arceffects.neoforge;

import com.itmecasey.arceffects.ArcEffectsMod;
import net.neoforged.fml.common.Mod;

/** NeoForge entry point. */
@Mod(ArcEffectsMod.MODID)
public final class NeoForgeArcEffects {
    public NeoForgeArcEffects() {
        ArcEffectsMod.init();
        if (net.neoforged.fml.loading.FMLEnvironment.getDist().isClient() && System.getenv("ARCEFFECTS_GALLERY") != null) {
            // the gallery tour is in src/dev, so it exists only in -PdevTools runs
            try {
                Class.forName("com.itmecasey.arceffects.dev.Gallery").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
