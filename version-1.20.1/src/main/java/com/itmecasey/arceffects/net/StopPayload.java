package com.itmecasey.arceffects.net;

import java.util.UUID;
import com.itmecasey.barelycore.api.network.BarelyCorePayload;
import com.itmecasey.barelycore.api.network.PayloadCodec;
import com.itmecasey.barelycore.api.network.PayloadType;
import net.minecraft.resources.ResourceLocation;

public record StopPayload(UUID id) implements BarelyCorePayload {
    public static final PayloadType<StopPayload> TYPE = new PayloadType<>(new ResourceLocation("arceffects", "stop"));
    public static final PayloadCodec<StopPayload> CODEC =
            PayloadCodec.of((buf, p) -> buf.writeUUID(p.id), buf -> new StopPayload(buf.readUUID()));

    @Override
    public PayloadType<StopPayload> type() {
        return TYPE;
    }
}
