package com.itmecasey.arceffects;

import com.itmecasey.arceffects.client.ArcClouds;
import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.client.ScreenFx;
import com.itmecasey.arceffects.client.ItemFlights;
import com.itmecasey.arceffects.net.CarryPayload;
import com.itmecasey.arceffects.net.CloudsPayload;
import com.itmecasey.arceffects.net.PlayPayload;
import com.itmecasey.arceffects.net.ScreenPayload;
import com.itmecasey.arceffects.net.StopPayload;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;

/** Everything the mod wires up through Barely Core. A loader's entry point calls {@link #init} from the mod constructor. */
public final class ArcEffectsMod {
    public static final String MODID = "arceffects";

    private ArcEffectsMod() {
    }

    /** Starts the dev checks when the build has them (-PdevTools) and they were asked for. */
    public static void dev(boolean client) {
        String name = client && System.getenv("ARCEFFECTS_CRAFTTWEAKERTEST") != null ? "CraftTweakerTestClient"
                : client && System.getenv("ARCEFFECTS_MODJSTEST") != null ? "ModJsTestClient"
                : System.getenv("ARCEFFECTS_SCRIPTTEST") != null ? (client ? "ScriptTestClient" : "ScriptTestServer")
                : System.getenv("ARCEFFECTS_NETTEST") != null ? (client ? "NetTestClient" : "NetTestServer")
                : client && System.getenv("ARCEFFECTS_GALLERY") != null ? "Gallery" : null;
        if (name == null) {
            return;
        }
        try {
            Class.forName("com.itmecasey.arceffects.dev." + name).getMethod("install").invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void init() {
        com.itmecasey.arceffects.server.Lasting.install();
        com.itmecasey.arceffects.server.script.ScriptRuntime.install();
        com.itmecasey.arceffects.script.modjs.ModJsBridge.install(com.itmecasey.arceffects.server.script.ScriptBackend::new);
        BarelyCorePayloads.optionalPlayToClient(CloudsPayload.TYPE, CloudsPayload.CODEC, (payload, player) -> ArcClouds.fromServer(payload.style()));
        BarelyCorePayloads.playToClient(PlayPayload.TYPE, PlayPayload.CODEC, (payload, player) -> EffectManager.play(payload));
        BarelyCorePayloads.playToClient(StopPayload.TYPE, StopPayload.CODEC, (payload, player) -> EffectManager.stop(payload.id()));
        BarelyCorePayloads.playToClient(CarryPayload.TYPE, CarryPayload.CODEC, (payload, player) -> ItemFlights.add(payload));
        BarelyCorePayloads.playToClient(ScreenPayload.TYPE, ScreenPayload.CODEC, (payload, player) -> ScreenFx.add(payload));
    }
}
