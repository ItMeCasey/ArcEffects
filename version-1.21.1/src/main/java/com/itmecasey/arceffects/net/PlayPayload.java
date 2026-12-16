package com.itmecasey.arceffects.net;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.core.Spec;
import com.itmecasey.arceffects.core.Tune;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
// core-bypass: the payload type is the vanilla interface; it is sent and received through BarelyCorePayloads
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

// core-bypass: the payload type is the vanilla interface; it is sent and received through BarelyCorePayloads
public record PlayPayload(UUID id, Spec spec, List<Anchor> anchors) implements CustomPacketPayload {
    private static final int MAX_ANCHORS = 64;
    public static final Type<PlayPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("arceffects", "play"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeUUID(p.id);
        Spec s = p.spec;
        buf.writeUtf(s.effect(), 64);
        buf.writeUtf(s.path(), 64);
        buf.writeUtf(s.style(), 64);
        buf.writeVarInt(s.mods());
        buf.writeInt(s.color());
        buf.writeFloat(s.width());
        buf.writeFloat(s.radius());
        buf.writeFloat(s.intensity());
        buf.writeFloat(s.speed());
        buf.writeVarInt(s.count());
        buf.writeVarInt(s.life());
        buf.writeFloat(s.light());
        buf.writeUtf(s.sound(), 128);
        Tune t = s.tune();
        for (int color : new int[] {t.halo(), t.body(), t.core(), t.second(), t.arc(), t.arcCore()}) {
            buf.writeInt(color);
        }
        buf.writeFloat(t.spread());
        buf.writeFloat(t.power());
        buf.writeFloat(t.strength());
        int n = Math.min(MAX_ANCHORS, p.anchors.size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            p.anchors.get(i).write(buf);
        }
    }, buf -> {
        UUID id = buf.readUUID();
        Spec spec = new Spec(buf.readUtf(64), buf.readUtf(64), buf.readUtf(64), buf.readVarInt(), buf.readInt(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readUtf(128),
                new Tune(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readFloat(), buf.readFloat(), buf.readFloat()));
        int n = Math.min(MAX_ANCHORS, buf.readVarInt());
        List<Anchor> anchors = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            anchors.add(Anchor.read(buf));
        }
        return new PlayPayload(id, spec, anchors);
    });

    @Override
    public Type<PlayPayload> type() {
        return TYPE;
    }
}
