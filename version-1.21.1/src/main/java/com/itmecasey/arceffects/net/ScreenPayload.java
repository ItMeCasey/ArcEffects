package com.itmecasey.arceffects.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
// core-bypass: the payload type is the vanilla interface; it is sent and received through BarelyCorePayloads
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

// core-bypass: the payload type is the vanilla interface; it is sent and received through BarelyCorePayloads
public record ScreenPayload(int kind, float amount, int ticks, int color) implements CustomPacketPayload {
    public static final int SHAKE = 0, RECOIL = 1, FOV = 2, FLASH = 3, HIT_MARKER = 4;
    public static final Type<ScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("arceffects", "screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScreenPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeByte(p.kind);
        buf.writeFloat(p.amount);
        buf.writeVarInt(p.ticks);
        buf.writeInt(p.color);
    }, buf -> new ScreenPayload(buf.readByte(), buf.readFloat(), buf.readVarInt(), buf.readInt()));

    @Override
    public Type<ScreenPayload> type() {
        return TYPE;
    }
}
