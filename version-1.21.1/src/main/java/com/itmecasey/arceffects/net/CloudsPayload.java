package com.itmecasey.arceffects.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
// core-bypass: the payload type is the vanilla interface; it is sent and received through BarelyCorePayloads
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Which generated clouds a client should show: one of the style names, or "off", plus an optional altitude override (NaN for default). */
// core-bypass: the payload type is the vanilla interface; it is sent and received through BarelyCorePayloads
public record CloudsPayload(String style, double height) implements CustomPacketPayload {
    public CloudsPayload(String style) {
        this(style, Double.NaN);
    }

    public static final Type<CloudsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("arceffects", "clouds"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CloudsPayload> CODEC =
            StreamCodec.of((buf, p) -> {
                buf.writeUtf(p.style, 64);
                buf.writeDouble(p.height);
            }, buf -> new CloudsPayload(buf.readUtf(64), buf.readDouble()));

    @Override
    public Type<CloudsPayload> type() {
        return TYPE;
    }
}
