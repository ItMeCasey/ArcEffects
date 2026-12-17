package com.itmecasey.arceffects.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
// core-bypass: the payload type is the vanilla interface; it is sent and received through BarelyCorePayloads
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Which generated clouds a client should show: one of the style names, or "off". */
// core-bypass: the payload type is the vanilla interface; it is sent and received through BarelyCorePayloads
public record CloudsPayload(String style) implements CustomPacketPayload {
    public static final Type<CloudsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("arceffects", "clouds"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CloudsPayload> CODEC =
            StreamCodec.of((buf, p) -> buf.writeUtf(p.style, 64), buf -> new CloudsPayload(buf.readUtf(64)));

    @Override
    public Type<CloudsPayload> type() {
        return TYPE;
    }
}
