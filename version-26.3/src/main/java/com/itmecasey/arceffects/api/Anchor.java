package com.itmecasey.arceffects.api;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Where an effect is attached. A point stays put; an entity or hand anchor is looked up again every frame, so the effect
 * follows it.
 *
 * @param entity the entity's id, or -1 for a fixed point
 * @param offset the point itself; or x, y, z as fractions of the entity's box; or right, up, forward from the hand's usual spot
 */
public record Anchor(Kind kind, int entity, boolean mainHand, Vec3 offset) {
    public enum Kind { POINT, ENTITY, HAND }

    public static Anchor at(Vec3 point) {
        return new Anchor(Kind.POINT, -1, true, point);
    }

    public static Anchor center(BlockPos pos) {
        return at(Vec3.atCenterOf(pos));
    }

    /** A spot on an entity, as fractions of its bounding box: (0.5, 0.5, 0.5) is its middle. */
    public static Anchor on(Entity entity, double x, double y, double z) {
        return new Anchor(Kind.ENTITY, entity.getId(), true, new Vec3(x, y, z));
    }

    public static Anchor middle(Entity entity) {
        return on(entity, 0.5, 0.5, 0.5);
    }

    /** The front of whatever the entity holds in that hand. */
    public static Anchor hand(Entity entity, InteractionHand hand) {
        return hand(entity, hand, Vec3.ZERO);
    }

    /** As {@link #hand(Entity, InteractionHand)}, moved right, up and forward by that many blocks to meet a particular model's muzzle. */
    public static Anchor hand(Entity entity, InteractionHand hand, Vec3 nudge) {
        return new Anchor(Kind.HAND, entity.getId(), hand == InteractionHand.MAIN_HAND, nudge);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeByte(kind.ordinal());
        buf.writeVarInt(entity + 1);
        buf.writeBoolean(mainHand);
        buf.writeDouble(offset.x);
        buf.writeDouble(offset.y);
        buf.writeDouble(offset.z);
    }

    public static Anchor read(FriendlyByteBuf buf) {
        int kind = buf.readByte();
        Kind k = kind >= 0 && kind < Kind.values().length ? Kind.values()[kind] : Kind.POINT;
        return new Anchor(k, buf.readVarInt() - 1, buf.readBoolean(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
    }
}
