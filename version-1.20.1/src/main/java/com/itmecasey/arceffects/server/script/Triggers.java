package com.itmecasey.arceffects.server.script;

import com.itmecasey.arceffects.ResourceIds;
import com.itmecasey.arceffects.script.EffectDef;
import com.itmecasey.arceffects.script.TriggerDef;
import com.itmecasey.arceffects.script.TriggerDef.On;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plays effects when things happen in the game. The mixins in {@code mixin} call in here for the things players and entities
 * do, and {@link #tick} watches for the rest. Server side only.
 */
public final class Triggers {
    private static Map<String, TriggerDef> indexed = Map.of();
    private static final Map<On, List<Map.Entry<String, TriggerDef>>> BY_EVENT = new EnumMap<>(On.class);
    /** Per trigger and player: the game time before which it may not fire again. */
    private static final Map<String, Long> READY = new HashMap<>();
    /** Per enter_area trigger: who was inside at the last look. */
    private static final Map<String, Set<UUID>> INSIDE = new HashMap<>();
    private static final Map<String, String> WEATHER = new HashMap<>();
    private static final Map<String, Map<Place, Ambient>> AMBIENT = new HashMap<>();
    private static final Set<String> missing = new HashSet<>();
    private static int ticks;

    private record Place(ServerLevel level, BlockPos pos) {
    }

    private static final class Ambient {
        UUID handle;
        long started = Long.MIN_VALUE / 2;
    }

    /** What happened, as far as a trigger cares. Anything that does not apply is null. */
    private record Happening(ServerLevel level, Entity source, Entity target, BlockPos pos, BlockState block, ItemStack item,
                             Vec3 point, Entity subject, String button) {
    }

    private Triggers() {
    }

    static void reset() {
        READY.clear();
        INSIDE.clear();
        WEATHER.clear();
        AMBIENT.clear();
        missing.clear();
    }

    private static List<Map.Entry<String, TriggerDef>> of(On on) {
        Map<String, TriggerDef> now = ScriptRuntime.TRIGGERS.all();
        if (now != indexed) {
            indexed = now;
            missing.clear();
            BY_EVENT.clear();
            now.entrySet().forEach(entry -> BY_EVENT.computeIfAbsent(entry.getValue().on, key -> new ArrayList<>()).add(entry));
        }
        return BY_EVENT.getOrDefault(on, List.of());
    }

    // called from the mixins

    public static void itemUse(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty() || player.isSpectator()) {
            return;
        }
        event(On.ITEM_USE, new Happening((ServerLevel) player.level(), player, null, null, null, stack, player.position(), null, null));
    }

    public static void blockClick(ServerPlayer player, ItemStack stack, BlockPos pos, boolean left) {
        if (player.isSpectator()) {
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        if (!level.isLoaded(pos)) {
            return;
        }
        event(On.BLOCK_CLICK, new Happening(level, player, null, pos.immutable(), level.getBlockState(pos), stack,
                Vec3.atCenterOf(pos), null, left ? "left" : "right"));
    }

    public static void blockPlace(ServerLevel level, Entity player, ItemStack stack, BlockPos pos) {
        event(On.BLOCK_PLACE, new Happening(level, player, null, pos.immutable(), level.getBlockState(pos), stack,
                Vec3.atCenterOf(pos), null, null));
    }

    public static void blockBreak(ServerPlayer player, ItemStack stack, BlockPos pos, BlockState was) {
        event(On.BLOCK_BREAK, new Happening((ServerLevel) player.level(), player, null, pos.immutable(), was, stack,
                Vec3.atCenterOf(pos), null, null));
    }

    public static void hurt(ServerLevel level, LivingEntity victim, DamageSource source) {
        if (Steps.acting || of(On.HIT_ENTITY).isEmpty() || !(source.getEntity() instanceof LivingEntity attacker) || attacker == victim) {
            return;
        }
        event(On.HIT_ENTITY, new Happening(level, attacker, victim, null, null, attacker.getMainHandItem(), victim.position(), victim, null));
    }

    public static void death(LivingEntity victim, DamageSource source) {
        if (Steps.acting || !(victim.level() instanceof ServerLevel level) || of(On.KILL).isEmpty()
                || !(source.getEntity() instanceof LivingEntity killer) || killer == victim) {
            return;
        }
        event(On.KILL, new Happening(level, killer, victim, null, null, killer.getMainHandItem(), victim.position(), victim, null));
    }

    public static void impact(Projectile projectile, HitResult hit) {
        if (!(projectile.level() instanceof ServerLevel level) || of(On.PROJECTILE_IMPACT).isEmpty() || hit.getType() == HitResult.Type.MISS) {
            return;
        }
        Entity target = hit instanceof EntityHitResult entity ? entity.getEntity() : null;
        BlockPos pos = hit instanceof BlockHitResult block ? block.getBlockPos().immutable() : null;
        event(On.PROJECTILE_IMPACT, new Happening(level, projectile.getOwner(), target, null,
                pos == null ? null : level.getBlockState(pos), null, hit.getLocation(), projectile, null));
    }

    private static void event(On on, Happening what) {
        if (Steps.acting) {
            return;
        }
        for (Map.Entry<String, TriggerDef> entry : of(on)) {
            if (matches(entry.getValue(), what)) {
                fire(entry.getKey(), entry.getValue(), what);
            }
        }
    }

    private static boolean matches(TriggerDef t, Happening what) {
        if (t.dimension != null && !t.dimension.equals(dimension(what.level))) {
            return false;
        }
        if (t.button != null && !t.button.equals(what.button)) {
            return false;
        }
        if (t.sneaking != null && (what.source == null || what.source.isShiftKeyDown() != t.sneaking)) {
            return false;
        }
        ItemStack stack = what.item != null ? what.item
                : what.source instanceof LivingEntity living ? living.getMainHandItem() : ItemStack.EMPTY;
        if (t.item != null && !isItem(stack, t.item)) {
            return false;
        }
        if (t.itemName != null && (stack.isEmpty() || !t.itemName.equals(stack.getHoverName().getString()))) {
            return false;
        }
        if (t.block != null && (what.block == null || !isBlock(what.block, t.block))) {
            return false;
        }
        return t.entity == null || (what.subject != null && isEntity(what.subject, t.entity));
    }

    private static String dimension(ServerLevel level) {
        return level.dimension().location().toString();
    }

    private static boolean isItem(ItemStack stack, String want) {
        if (stack.isEmpty()) {
            return false;
        }
        return want.startsWith("#") ? stack.is(TagKey.create(Registries.ITEM, ResourceIds.of(want.substring(1))))
                : stack.getItemHolder().unwrapKey().map(k -> k.location().toString().equals(want)).orElse(false);
    }

    private static boolean isBlock(BlockState state, String want) {
        return want.startsWith("#") ? state.is(TagKey.create(Registries.BLOCK, ResourceIds.of(want.substring(1))))
                : state.getBlockHolder().unwrapKey().map(k -> k.location().toString().equals(want)).orElse(false);
    }

    private static boolean isEntity(Entity entity, String want) {
        var reg = entity.level().registryAccess().registryOrThrow(Registries.ENTITY_TYPE);
        return want.startsWith("#")
                ? reg.wrapAsHolder(entity.getType()).is(TagKey.create(Registries.ENTITY_TYPE, ResourceIds.of(want.substring(1))))
                : String.valueOf(reg.getKey(entity.getType())).equals(want);
    }

    private static void fire(String id, TriggerDef t, Happening what) {
        long now = what.level.getGameTime();
        String key = id + '|' + (what.source == null ? "" : what.source.getUUID());
        Long ready = READY.get(key);
        // a time far ahead of the clock was set in another world
        if (ready != null && now < ready && ready - now <= Math.max(1, t.cooldown)) {
            return;
        }
        if (t.chance < 1 && what.level.getRandom().nextDouble() >= t.chance) {
            return;
        }
        EffectDef effect = ScriptRuntime.EFFECTS.get(t.play);
        if (effect == null) {
            if (missing.add(id)) {
                ScriptRuntime.LOGGER.warn("Arc Effects: trigger {} plays {}, and there is no effect with that id", id, t.play);
            }
            return;
        }
        // right-clicking a block with an item is reported twice in one tick, so item_use never fires twice in the same one
        int wait = t.on == On.ITEM_USE ? Math.max(1, t.cooldown) : t.cooldown;
        if (wait > 0) {
            READY.put(key, now + wait);
        }
        Entity target = what.target;
        Vec3 origin = what.point;
        switch (t.at) {
            case SELF -> origin = what.source != null ? what.source.position() : what.point;
            case TARGET -> origin = what.target != null ? what.target.position() : what.point;
            case BLOCK -> origin = what.pos != null ? Vec3.atCenterOf(what.pos) : what.point;
            case LOOK -> {
                if (what.source != null) {
                    HitResult look = look(what.source, t.range);
                    origin = look.getLocation();
                    if (look instanceof EntityHitResult hit) {
                        target = hit.getEntity();
                    }
                }
            }
        }
        if (t.offset != null) {
            origin = origin.add(t.offset[0], t.offset[1], t.offset[2]);
        }
        ScriptRuntime.play(t.play, effect, what.level, origin, what.source, target, t.overrides);
    }

    /** What the entity is looking at: an entity, a block face, or the point at the end of its reach. */
    static HitResult look(Entity viewer, double range) {
        Vec3 from = viewer.getEyePosition(), dir = viewer.getViewVector(1), to = from.add(dir.scale(range));
        BlockHitResult block = viewer.level().clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, viewer));
        Vec3 end = block.getType() == HitResult.Type.MISS ? to : block.getLocation();
        AABB sweep = new AABB(from, end).inflate(1);
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(viewer, from, end, sweep,
                e -> !e.isSpectator() && e.isPickable(), from.distanceToSqr(end));
        return entity != null ? entity : block;
    }

    // things nobody reports, so they are watched for

    static void tick(MinecraftServer server) {
        ticks++;
        if (ticks % 5 == 0) {
            areas(server);
        }
        if (ticks % 20 == 0) {
            weather(server);
            scan(server);
            if (READY.size() > 4096) {
                long now = server.overworld().getGameTime();
                READY.values().removeIf(ready -> ready <= now);
            }
        }
        replay();
    }

    private static void areas(MinecraftServer server) {
        for (Map.Entry<String, TriggerDef> entry : of(On.ENTER_AREA)) {
            TriggerDef t = entry.getValue();
            Set<UUID> before = INSIDE.computeIfAbsent(entry.getKey(), key -> new HashSet<>());
            Set<UUID> now = new HashSet<>();
            double[] a = t.area;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Vec3 p = player.position();
                if (player.isSpectator() || p.x < a[0] || p.y < a[1] || p.z < a[2] || p.x > a[3] || p.y > a[4] || p.z > a[5]) {
                    continue;
                }
                Happening what = new Happening((ServerLevel) player.level(), player, null, null, null, null, p, null, null);
                if (!matches(t, what)) {
                    continue;
                }
                now.add(player.getUUID());
                if (!before.contains(player.getUUID())) {
                    fire(entry.getKey(), t, what);
                }
            }
            before.clear();
            before.addAll(now);
        }
    }

    private static void weather(MinecraftServer server) {
        List<Map.Entry<String, TriggerDef>> triggers = of(On.WEATHER_CHANGE);
        for (ServerLevel level : server.getAllLevels()) {
            String now = level.isThundering() ? "thunder" : level.isRaining() ? "rain" : "clear";
            String before = WEATHER.put(dimension(level), now);
            if (before == null || before.equals(now)) {
                continue;
            }
            for (Map.Entry<String, TriggerDef> entry : triggers) {
                TriggerDef t = entry.getValue();
                if ((t.weather != null && !t.weather.equals(now)) || (t.dimension != null && !t.dimension.equals(dimension(level)))) {
                    continue;
                }
                for (ServerPlayer player : List.copyOf(level.players())) {
                    if (!player.isSpectator()) {
                        fire(entry.getKey(), t, new Happening(level, player, null, null, null, null, player.position(), null, null));
                    }
                }
            }
        }
    }

    private static void scan(MinecraftServer server) {
        List<Map.Entry<String, TriggerDef>> triggers = of(On.BLOCK_AMBIENT);
        Set<String> alive = new HashSet<>();
        for (Map.Entry<String, TriggerDef> entry : triggers) {
            alive.add(entry.getKey());
            TriggerDef t = entry.getValue();
            Set<Place> wanted = new HashSet<>();
            for (ServerLevel level : server.getAllLevels()) {
                if (t.dimension != null && !t.dimension.equals(dimension(level))) {
                    continue;
                }
                Map<BlockPos, Double> found = new HashMap<>();
                for (ServerPlayer player : level.players()) {
                    find(level, player.blockPosition(), t, found);
                }
                found.entrySet().stream().sorted(Comparator.comparingDouble(Map.Entry::getValue)).limit(t.max)
                        .forEach(block -> wanted.add(new Place(level, block.getKey())));
            }
            Map<Place, Ambient> playing = AMBIENT.computeIfAbsent(entry.getKey(), key -> new HashMap<>());
            for (Iterator<Map.Entry<Place, Ambient>> it = playing.entrySet().iterator(); it.hasNext();) {
                Map.Entry<Place, Ambient> one = it.next();
                if (!wanted.contains(one.getKey())) {
                    if (one.getValue().handle != null) {
                        ScriptRuntime.stop(one.getValue().handle);
                    }
                    it.remove();
                }
            }
            wanted.forEach(place -> playing.computeIfAbsent(place, key -> new Ambient()));
        }
        // triggers that a reload or a script took away
        for (Iterator<Map.Entry<String, Map<Place, Ambient>>> it = AMBIENT.entrySet().iterator(); it.hasNext();) {
            Map.Entry<String, Map<Place, Ambient>> entry = it.next();
            if (!alive.contains(entry.getKey())) {
                entry.getValue().values().forEach(one -> {
                    if (one.handle != null) {
                        ScriptRuntime.stop(one.handle);
                    }
                });
                it.remove();
            }
        }
    }

    private static void find(ServerLevel level, BlockPos around, TriggerDef t, Map<BlockPos, Double> found) {
        int r = (int) t.range;
        for (int cx = SectionPos.blockToSectionCoord(around.getX() - r); cx <= SectionPos.blockToSectionCoord(around.getX() + r); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(around.getZ() - r); cz <= SectionPos.blockToSectionCoord(around.getZ() + r); cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (int cy = SectionPos.blockToSectionCoord(around.getY() - r); cy <= SectionPos.blockToSectionCoord(around.getY() + r); cy++) {
                    int index = chunk.getSectionIndexFromSectionY(cy);
                    if (index < 0 || index >= chunk.getSections().length) {
                        continue;
                    }
                    LevelChunkSection section = chunk.getSections()[index];
                    if (section.hasOnlyAir() || !section.maybeHas(state -> isBlock(state, t.block))) {
                        continue;
                    }
                    for (int x = 0; x < 16; x++) {
                        for (int y = 0; y < 16; y++) {
                            for (int z = 0; z < 16; z++) {
                                BlockPos pos = new BlockPos((cx << 4) + x, (cy << 4) + y, (cz << 4) + z);
                                double d = pos.distSqr(around);
                                if (d <= (double) r * r && isBlock(section.getBlockState(x, y, z), t.block)) {
                                    found.merge(pos, d, Math::min);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static void replay() {
        if (AMBIENT.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Map<Place, Ambient>> entry : AMBIENT.entrySet()) {
            TriggerDef t = ScriptRuntime.TRIGGERS.get(entry.getKey());
            EffectDef effect = t == null ? null : ScriptRuntime.EFFECTS.get(t.play);
            if (effect == null) {
                continue;
            }
            for (Map.Entry<Place, Ambient> one : entry.getValue().entrySet()) {
                Ambient ambient = one.getValue();
                if (ambient.handle != null && ScriptRuntime.running(ambient.handle)) {
                    continue;
                }
                ServerLevel level = one.getKey().level();
                long now = level.getGameTime();
                if (now - ambient.started < Math.max(t.every, 5)) {
                    continue;
                }
                Vec3 origin = Vec3.atCenterOf(one.getKey().pos());
                if (t.offset != null) {
                    origin = origin.add(t.offset[0], t.offset[1], t.offset[2]);
                }
                ambient.started = now;
                ambient.handle = ScriptRuntime.play(t.play, effect, level, origin, null, null, t.overrides);
            }
        }
    }
}
