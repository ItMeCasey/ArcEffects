package com.itmecasey.arceffects.net;

import com.itmecasey.arceffects.api.Anchor;
import java.util.List;
import com.itmecasey.barelycore.api.network.BarelyCorePayload;
import com.itmecasey.barelycore.api.network.PayloadCodec;
import com.itmecasey.barelycore.api.network.PayloadType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Items to show riding a stream from one anchor back to another. */
public record CarryPayload(Anchor from, Anchor to, List<ItemStack> items, int ticks) implements BarelyCorePayload {
    public static final PayloadType<CarryPayload> TYPE = new PayloadType<>(new ResourceLocation("arceffects", "carry"));
    public static final PayloadCodec<CarryPayload> CODEC = PayloadCodec.of((buf, p) -> {
        p.from.write(buf);
        p.to.write(buf);
        int count = Math.min(16, p.items.size());
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            buf.writeItem(p.items.get(i));
        }
        buf.writeVarInt(p.ticks);
    }, buf -> {
        Anchor from = Anchor.read(buf), to = Anchor.read(buf);
        int count = Math.min(16, buf.readVarInt());
        List<ItemStack> items = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++) {
            items.add(buf.readItem());
        }
        return new CarryPayload(from, to, items, buf.readVarInt());
    });

    @Override
    public PayloadType<CarryPayload> type() {
        return TYPE;
    }
}
