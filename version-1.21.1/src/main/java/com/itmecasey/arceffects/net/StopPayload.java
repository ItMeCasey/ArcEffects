package com.itmecasey.arceffects.net;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
// core-bypass: the payload type is the vanilla interface; it is sent and received through BarelyCorePayloads
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

// core-bypass: the payload type is the vanilla interface; it is sent and received through BarelyCorePayloads
public record StopPayload(UUID id) implements CustomPacketPayload {
    public static final Type<StopPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("arceffects", "stop"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StopPayload> CODEC =
            StreamCodec.of((buf, p) -> buf.writeUUID(p.id), buf -> new StopPayload(buf.readUUID()));

    @Override
    public Type<StopPayload> type() {
        return TYPE;
    }
}
