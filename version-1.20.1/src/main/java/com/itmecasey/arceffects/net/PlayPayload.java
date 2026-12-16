package com.itmecasey.arceffects.net;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.core.Spec;
import com.itmecasey.arceffects.core.Tune;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.itmecasey.barelycore.api.network.BarelyCorePayload;
import com.itmecasey.barelycore.api.network.PayloadCodec;
import com.itmecasey.barelycore.api.network.PayloadType;
import net.minecraft.resources.ResourceLocation;

public record PlayPayload(UUID id, Spec spec, List<Anchor> anchors) implements BarelyCorePayload {
    private static final int MAX_ANCHORS = 64;
    public static final PayloadType<PlayPayload> TYPE = new PayloadType<>(new ResourceLocation("arceffects", "play"));
    public static final PayloadCodec<PlayPayload> CODEC = PayloadCodec.of((buf, p) -> {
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
    public PayloadType<PlayPayload> type() {
        return TYPE;
    }
}
