package com.itmecasey.arceffects.fabric;

import com.itmecasey.arceffects.ArcEffectsMod;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/** Fabric entry point. */
public final class FabricArcEffects implements ModInitializer {
    @Override
    public void onInitialize() {
        ArcEffectsMod.init();
        ArcEffectsMod.dev(FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT);
    }
}
