package com.itmecasey.arceffects;

import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.client.ScreenFx;
import com.itmecasey.arceffects.client.ItemFlights;
import com.itmecasey.arceffects.net.CarryPayload;
import com.itmecasey.arceffects.net.PlayPayload;
import com.itmecasey.arceffects.net.ScreenPayload;
import com.itmecasey.arceffects.net.StopPayload;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;

/** Everything the mod wires up through Barely Core. A loader's entry point calls {@link #init} from the mod constructor. */
public final class ArcEffectsMod {
    public static final String MODID = "arceffects";

    private ArcEffectsMod() {
    }

    public static void init() {
        com.itmecasey.arceffects.server.Lasting.install();
        BarelyCorePayloads.playToClient(PlayPayload.TYPE, PlayPayload.CODEC, (payload, player) -> EffectManager.play(payload));
        BarelyCorePayloads.playToClient(StopPayload.TYPE, StopPayload.CODEC, (payload, player) -> EffectManager.stop(payload.id()));
        BarelyCorePayloads.playToClient(CarryPayload.TYPE, CarryPayload.CODEC, (payload, player) -> ItemFlights.add(payload));
        BarelyCorePayloads.playToClient(ScreenPayload.TYPE, ScreenPayload.CODEC, (payload, player) -> ScreenFx.add(payload));
    }
}
