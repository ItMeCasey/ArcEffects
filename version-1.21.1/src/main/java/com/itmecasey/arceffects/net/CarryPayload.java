package com.itmecasey.arceffects.net;

import com.itmecasey.arceffects.api.Anchor;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
// core-bypass: the payload type is the vanilla interface; it is sent and received through BarelyCorePayloads
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Items to show riding a stream from one anchor back to another. */
// core-bypass: the payload type is the vanilla interface; it is sent and received through BarelyCorePayloads
public record CarryPayload(Anchor from, Anchor to, List<ItemStack> items, int ticks) implements CustomPacketPayload {
    public static final Type<CarryPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("arceffects", "carry"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> ITEMS = ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(16));
    public static final StreamCodec<RegistryFriendlyByteBuf, CarryPayload> CODEC = StreamCodec.of((buf, p) -> {
        p.from.write(buf);
        p.to.write(buf);
        ITEMS.encode(buf, p.items);
        buf.writeVarInt(p.ticks);
    }, buf -> new CarryPayload(Anchor.read(buf), Anchor.read(buf), ITEMS.decode(buf), buf.readVarInt()));

    @Override
    public Type<CarryPayload> type() {
        return TYPE;
    }
}
