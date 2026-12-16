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
 * @param offset the point itself; or x, y, z as fractions of the entity's box; or right, up, forward of the hand point in
 *               first person; or, for a look anchor, the range in x
 * @param other right, up, forward of the hand point as seen from outside
 */
public record Anchor(Kind kind, int entity, boolean mainHand, Vec3 offset, Vec3 other) {
    /** Where a held item's tip usually is: right, up and forward of the eyes, in first person and from outside. */
    private static final Vec3 ITEM_FIRST = new Vec3(0.8, -0.07, 0.995), ITEM_THIRD = new Vec3(0.34, -0.42, 0.75);
    public enum Kind { POINT, ENTITY, HAND, LOOK }

    public static Anchor at(Vec3 point) {
        return new Anchor(Kind.POINT, -1, true, point, Vec3.ZERO);
    }

    public static Anchor center(BlockPos pos) {
        return at(Vec3.atCenterOf(pos));
    }

    /** A spot on an entity, as fractions of its bounding box: (0.5, 0.5, 0.5) is its middle. */
    public static Anchor on(Entity entity, double x, double y, double z) {
        return new Anchor(Kind.ENTITY, entity.getId(), true, new Vec3(x, y, z), Vec3.ZERO);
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
        return hand(entity, hand, ITEM_FIRST.add(nudge), ITEM_THIRD.add(nudge));
    }

    /**
     * A muzzle on a particular item model. Both offsets are right, up and forward of the eyes, in blocks, for the right hand
     * (the left is mirrored): one for the holder's own first person view, one for how everybody else sees them.
     */
    public static Anchor hand(Entity entity, InteractionHand hand, Vec3 firstPerson, Vec3 thirdPerson) {
        return new Anchor(Kind.HAND, entity.getId(), hand == InteractionHand.MAIN_HAND, firstPerson, thirdPerson);
    }

    /**
     * Whatever block the entity is looking at, within {@code range} blocks, found again every frame. An effect with a look
     * anchor is not drawn while the entity is looking at nothing.
     */
    public static Anchor look(Entity entity, double range) {
        return new Anchor(Kind.LOOK, entity.getId(), true, new Vec3(range, 0, 0), Vec3.ZERO);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeByte(kind.ordinal());
        buf.writeVarInt(entity + 1);
        buf.writeBoolean(mainHand);
        buf.writeDouble(offset.x);
        buf.writeDouble(offset.y);
        buf.writeDouble(offset.z);
        buf.writeDouble(other.x);
        buf.writeDouble(other.y);
        buf.writeDouble(other.z);
    }

    public static Anchor read(FriendlyByteBuf buf) {
        int kind = buf.readByte();
        Kind k = kind >= 0 && kind < Kind.values().length ? Kind.values()[kind] : Kind.POINT;
        return new Anchor(k, buf.readVarInt() - 1, buf.readBoolean(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
    }
}
