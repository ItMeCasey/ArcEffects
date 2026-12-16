package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.net.CarryPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Items riding a stream home: they leave the far anchor one after another and speed up into the near one. */
public final class ItemFlights {
    private record Flight(Anchor from, Anchor to, ItemStack stack, double start, int ticks) {
    }

    private static final List<Flight> FLIGHTS = new ArrayList<>();

    private ItemFlights() {
    }

    public static void add(CarryPayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || payload.ticks() <= 0) {
            return;
        }
        for (int i = 0; i < payload.items().size() && FLIGHTS.size() < 256; i++) {
            FLIGHTS.add(new Flight(payload.from(), payload.to(), payload.items().get(i), level.getGameTime() + i * 2.0, payload.ticks()));
        }
    }

    public static void clear() {
        FLIGHTS.clear();
    }

    static void submit(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camera, float partialTick) {
        if (FLIGHTS.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        double time = level.getGameTime() + partialTick;
        FLIGHTS.removeIf(f -> time - f.start > f.ticks || f.start - time > 100);
        for (Flight flight : FLIGHTS) {
            Vec3 from = EffectManager.resolve(level, flight.from, partialTick), to = EffectManager.resolve(level, flight.to, partialTick);
            if (time < flight.start || from == null || to == null) {
                continue;
            }
            double progress = Math.min(1, (time - flight.start) / flight.ticks);
            Vec3 at = wave(from, to, 1 - progress * progress, time).subtract(camera);
            float scale = (float) (1.9 - 1.3 * progress);
            ItemStackRenderState state = new ItemStackRenderState();
            minecraft.getItemModelResolver().updateForTopItem(state, flight.stack, ItemDisplayContext.GROUND, level, null, 0);
            poseStack.pushPose();
            poseStack.translate(at.x, at.y, at.z);
            poseStack.scale(scale, scale, scale);
            poseStack.mulPose(Axis.YP.rotationDegrees((float) (time * 25 % 360)));
            poseStack.translate(0.0F, -0.1F, 0.0F);
            state.submit(poseStack, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    /** The same wave the drill's stream is drawn along. */
    private static Vec3 wave(Vec3 from, Vec3 to, double t, double time) {
        Vec3 axis = to.subtract(from).normalize();
        Vec3 side = axis.cross(Math.abs(axis.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 other = side.cross(axis).normalize();
        double angle = t * to.subtract(from).length() * 0.42 * Math.PI * 2 + time * 0.55;
        double edge = Math.min(t, 1 - t) / 0.2;
        double reach = 0.16 * (edge >= 1 ? 1 : edge <= 0 ? 0 : edge * edge * (3 - 2 * edge));
        return from.lerp(to, t).add(side.scale(Math.sin(angle) * reach)).add(other.scale(Math.sin(angle * 0.63 + 1.7) * reach * 0.6));
    }
}
