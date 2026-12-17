package com.itmecasey.arceffects.net;

import com.itmecasey.barelycore.api.network.BarelyCorePayload;
import com.itmecasey.barelycore.api.network.PayloadCodec;
import com.itmecasey.barelycore.api.network.PayloadType;
import net.minecraft.resources.ResourceLocation;

/** Which generated clouds a client should show: one of the style names, or "off". */
public record CloudsPayload(String style) implements BarelyCorePayload {
    public static final PayloadType<CloudsPayload> TYPE = new PayloadType<>(new ResourceLocation("arceffects", "clouds"));
    public static final PayloadCodec<CloudsPayload> CODEC =
            PayloadCodec.of((buf, p) -> buf.writeUtf(p.style, 64), buf -> new CloudsPayload(buf.readUtf(64)));

    @Override
    public PayloadType<CloudsPayload> type() {
        return TYPE;
    }
}
