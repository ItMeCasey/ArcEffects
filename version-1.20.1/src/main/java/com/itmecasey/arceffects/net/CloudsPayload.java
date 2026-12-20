package com.itmecasey.arceffects.net;

import com.itmecasey.barelycore.api.network.BarelyCorePayload;
import com.itmecasey.barelycore.api.network.PayloadCodec;
import com.itmecasey.barelycore.api.network.PayloadType;
import net.minecraft.resources.ResourceLocation;

/** Which generated clouds a client should show: one of the style names, or "off", plus an optional altitude override (NaN for default). */
public record CloudsPayload(String style, double height) implements BarelyCorePayload {
    public CloudsPayload(String style) {
        this(style, Double.NaN);
    }

    public static final PayloadType<CloudsPayload> TYPE = new PayloadType<>(new ResourceLocation("arceffects", "clouds"));
    public static final PayloadCodec<CloudsPayload> CODEC =
            PayloadCodec.of((buf, p) -> {
                buf.writeUtf(p.style, 64);
                buf.writeDouble(p.height);
            }, buf -> new CloudsPayload(buf.readUtf(64), buf.readDouble()));

    @Override
    public PayloadType<CloudsPayload> type() {
        return TYPE;
    }
}
