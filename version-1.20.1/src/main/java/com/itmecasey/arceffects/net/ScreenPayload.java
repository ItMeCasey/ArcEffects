package com.itmecasey.arceffects.net;

import com.itmecasey.arceffects.ResourceIds;
import com.itmecasey.barelycore.api.network.BarelyCorePayload;
import com.itmecasey.barelycore.api.network.PayloadCodec;
import com.itmecasey.barelycore.api.network.PayloadType;

public record ScreenPayload(int kind, float amount, int ticks, int color) implements BarelyCorePayload {
    public static final int SHAKE = 0, RECOIL = 1, FOV = 2, FLASH = 3, HIT_MARKER = 4;
    public static final PayloadType<ScreenPayload> TYPE = new PayloadType<>(ResourceIds.of("arceffects", "screen"));
    public static final PayloadCodec<ScreenPayload> CODEC = PayloadCodec.of((buf, p) -> {
        buf.writeByte(p.kind);
        buf.writeFloat(p.amount);
        buf.writeVarInt(p.ticks);
        buf.writeInt(p.color);
    }, buf -> new ScreenPayload(buf.readByte(), buf.readFloat(), buf.readVarInt(), buf.readInt()));

    @Override
    public PayloadType<ScreenPayload> type() {
        return TYPE;
    }
}
