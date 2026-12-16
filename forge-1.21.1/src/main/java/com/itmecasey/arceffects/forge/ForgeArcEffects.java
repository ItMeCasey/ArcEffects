package com.itmecasey.arceffects.forge;

import com.itmecasey.arceffects.ArcEffectsMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Forge entry point. */
@Mod(ArcEffectsMod.MODID)
public final class ForgeArcEffects {
    public ForgeArcEffects() {
        ArcEffectsMod.init();
        boolean client = FMLEnvironment.dist == Dist.CLIENT;
        if (client) {
            ForgeClient.install();
        }
        ArcEffectsMod.dev(client);
    }
}
