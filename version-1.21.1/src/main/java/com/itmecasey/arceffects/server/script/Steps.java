package com.itmecasey.arceffects.server.script;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ScreenEffects;
import com.itmecasey.arceffects.core.Spec;
import com.itmecasey.arceffects.script.Layer;
import com.itmecasey.arceffects.script.Pos;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Carries out one layer of a running effect. */
final class Steps {
    /** True while an effect is changing the game, so the hurt, deaths and so on that it causes do not set off triggers. */
    static boolean acting;
    private static final Set<String> complained = new HashSet<>();

    private Steps() {
    }

    static void run(ScriptRuntime.Running running, Layer layer) {
        ServerLevel level = running.level;
        Vec3 scatter = Vec3.ZERO;
        if (layer.scatter > 0) {
            double angle = level.getRandom().nextDouble() * Math.PI * 2, far = Math.sqrt(level.getRandom().nextDouble()) * layer.scatter;
            scatter = new Vec3(Math.cos(angle) * far, 0, Math.sin(angle) * far);
        }
        Vec3 at = point(running, layer.from, scatter);
        switch (layer.kind) {
            case VISUAL -> {
                List<Anchor> anchors = new ArrayList<>();
                anchors.add(anchor(running, layer.from, scatter));
                if (layer.to != null) {
                    anchors.add(anchor(running, layer.to, scatter));
                }
                Spec spec = running.overrides.apply(layer.spec);
                ScriptRuntime.send(running, spec, List.copyOf(anchors), at);
            }
            case SOUND -> level.playSound(null, at.x, at.y, at.z, SoundEvent.createVariableRangeEvent(ResourceLocation.parse(layer.id)),
                    SoundSource.AMBIENT, layer.volume, layer.pitch);
            case SCREEN -> {
                for (ServerPlayer player : players(running, layer, at)) {
                    if (layer.shake != 0) {
                        ScreenEffects.shake(player, layer.shake, layer.ticks);
                    }
                    if (layer.recoil != 0) {
                        ScreenEffects.recoil(player, layer.recoil, layer.ticks);
                    }
                    if (layer.fov != 0) {
                        ScreenEffects.fovKick(player, layer.fov, layer.ticks);
                    }
                    if (layer.flash >= 0) {
                        ScreenEffects.flash(player, layer.flash, layer.flashAmount, layer.ticks);
                    }
                }
            }
            case CLOUDS -> {
                for (ServerPlayer player : players(running, layer, at)) {
                    ScriptClouds.send(player, layer.id);
                }
            }
            default -> {
                if (!ScriptConfig.gameplay()) {
                    return;
                }
                boolean before = acting;
                acting = true;
                try {
                    gameplay(running, layer, at);
                } finally {
                    acting = before;
                }
            }
        }
    }

    private static void gameplay(ScriptRuntime.Running running, Layer layer, Vec3 at) {
        ServerLevel level = running.level;
        switch (layer.kind) {
            case DAMAGE -> {
                DamageSource source = damage(running, layer.id);
                if (source == null) {
                    return;
                }
                for (LivingEntity entity : living(running, layer, at)) {
                    entity.hurt(source, layer.amount);
                }
            }
            case FIRE -> {
                for (LivingEntity entity : living(running, layer, at)) {
                    entity.igniteForTicks(layer.ticks);
                }
            }
            case HEAL -> {
                for (LivingEntity entity : living(running, layer, at)) {
                    entity.heal(layer.amount);
                }
            }
            case KNOCKBACK -> {
                for (LivingEntity entity : living(running, layer, at)) {
                    Vec3 away = entity.position().subtract(at);
                    away = new Vec3(away.x, 0, away.z);
                    away = away.lengthSqr() < 1e-6 ? Vec3.ZERO : away.normalize().scale(layer.amount);
                    entity.push(away.x, layer.up, away.z);
                    entity.hurtMarked = true;
                    // a player moves themselves, so theirs has to be sent to them
                    if (entity instanceof ServerPlayer player) {
                        player.connection.send(new ClientboundSetEntityMotionPacket(player));
                    }
                }
            }
            case POTION -> {
                var effect = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(layer.id));
                if (effect.isEmpty()) {
                    complain(running.id + ": there is no status effect called " + layer.id);
                    return;
                }
                Holder<MobEffect> holder = effect.get();
                for (LivingEntity entity : living(running, layer, at)) {
                    entity.addEffect(new MobEffectInstance(holder, layer.ticks, layer.amplifier));
                }
            }
            case BREAK_BLOCKS -> breakBlocks(running, layer, at);
            default -> {
            }
        }
    }

    private static void breakBlocks(ScriptRuntime.Running running, Layer layer, Vec3 at) {
        if (!ScriptConfig.blockBreaking()) {
            complain(running.id + ": break_blocks did nothing, because allowBlockBreaking is off in arceffects-scripting.toml");
            return;
        }
        ServerLevel level = running.level;
        Entity by = present(running, running.source);
        int r = (int) Math.ceil(layer.radius);
        BlockPos middle = BlockPos.containing(at);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-r, -r, -r), middle.offset(r, r, r))) {
            if (pos.distSqr(middle) > layer.radius * layer.radius || !level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            float hardness = state.getDestroySpeed(level, pos);
            if (state.isAir() || state.hasBlockEntity() || hardness < 0 || hardness > layer.maxHardness) {
                continue;
            }
            if (by instanceof ServerPlayer player && (!player.mayBuild() || !level.mayInteract(player, pos))) {
                continue;
            }
            level.destroyBlock(pos.immutable(), layer.drop, by);
        }
    }

    private static DamageSource damage(ScriptRuntime.Running running, String id) {
        var type = running.level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                .get(ResourceKey.<DamageType>create(Registries.DAMAGE_TYPE, ResourceLocation.parse(id)));
        if (type.isEmpty()) {
            complain(running.id + ": there is no damage type called " + id);
            return null;
        }
        Entity by = present(running, running.source);
        return by == null ? new DamageSource(type.get()) : new DamageSource(type.get(), by);
    }

    private static void complain(String what) {
        if (complained.size() < 512 && complained.add(what)) {
            ScriptRuntime.LOGGER.warn("Arc Effects: {}", what);
        }
    }

    /** The entity, if it is still in the effect's world. */
    private static Entity present(ScriptRuntime.Running running, Entity entity) {
        return entity != null && !entity.isRemoved() && entity.level() == running.level ? entity : null;
    }

    private static List<LivingEntity> living(ScriptRuntime.Running running, Layer layer, Vec3 at) {
        List<LivingEntity> out = new ArrayList<>();
        switch (layer.who) {
            case "self" -> {
                if (present(running, running.source) instanceof LivingEntity self && self.isAlive()) {
                    out.add(self);
                }
            }
            case "target" -> {
                if (present(running, running.target) instanceof LivingEntity target && target.isAlive()) {
                    out.add(target);
                }
            }
            default -> {
                double r = layer.radius;
                for (LivingEntity entity : running.level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r))) {
                    if (!entity.isAlive() || entity.isSpectator() || (entity == running.source && !layer.includeSelf)) {
                        continue;
                    }
                    // measured to the nearest part of the entity, so big mobs are not missed
                    if (entity.getBoundingBox().distanceToSqr(at) <= r * r) {
                        out.add(entity);
                    }
                }
            }
        }
        return out;
    }

    private static List<ServerPlayer> players(ScriptRuntime.Running running, Layer layer, Vec3 at) {
        List<ServerPlayer> out = new ArrayList<>();
        switch (layer.who) {
            case "self" -> {
                if (present(running, running.source) instanceof ServerPlayer player) {
                    out.add(player);
                }
            }
            case "target" -> {
                if (present(running, running.target) instanceof ServerPlayer player) {
                    out.add(player);
                }
            }
            default -> {
                for (ServerPlayer player : running.level.players()) {
                    if (player.position().distanceToSqr(at) <= layer.radius * layer.radius) {
                        out.add(player);
                    }
                }
            }
        }
        return out;
    }

    private static Entity entity(ScriptRuntime.Running running, Pos pos) {
        return switch (pos.base()) {
            case ORIGIN -> null;
            case SELF, HAND -> present(running, running.source);
            case TARGET -> present(running, running.target);
        };
    }

    private static Anchor anchor(ScriptRuntime.Running running, Pos pos, Vec3 scatter) {
        Entity entity = entity(running, pos);
        if (entity == null) {
            return Anchor.at(point(running, pos, scatter));
        }
        if (pos.base() == Pos.Base.HAND) {
            return Anchor.hand(entity, InteractionHand.MAIN_HAND, new Vec3(pos.x(), pos.y(), pos.z()));
        }
        // entity anchors are fractions of the entity's box
        double width = Math.max(0.1, entity.getBbWidth()), height = Math.max(0.1, entity.getBbHeight());
        return Anchor.on(entity, 0.5 + pos.x() / width, 0.5 + pos.y() / height, 0.5 + pos.z() / width);
    }

    private static Vec3 point(ScriptRuntime.Running running, Pos pos, Vec3 scatter) {
        Entity entity = entity(running, pos);
        if (entity == null) {
            boolean cast = running.start != null && (pos.base() == Pos.Base.SELF || pos.base() == Pos.Base.HAND);
            Vec3 base = cast ? running.start : running.origin;
            // a hand offset is right, up, forward and means nothing without the hand
            return pos.base() == Pos.Base.HAND ? base.add(scatter) : base.add(pos.x(), pos.y(), pos.z()).add(scatter);
        }
        if (pos.base() == Pos.Base.HAND) {
            return entity.getEyePosition();
        }
        return entity.getBoundingBox().getCenter().add(pos.x(), pos.y(), pos.z());
    }
}
