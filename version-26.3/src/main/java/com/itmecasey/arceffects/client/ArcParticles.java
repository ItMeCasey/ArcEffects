package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.core.Canvas;
import com.itmecasey.arceffects.core.Motes;
import com.itmecasey.arceffects.core.V;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.core.particles.VibrationParticleOption;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Draws Arc Effects' particles in place of vanilla's. Off until something turns it on: a mod with {@link #setEnabled}, or
 * a player with {@code /arcparticles on}. Particles from other mods are never touched.
 */
public final class ArcParticles {
    private static final Motes MOTES = new Motes();
    private static boolean enabled;
    private static boolean suppressVanillaFire;
    private static ClientLevel level;

    private ArcParticles() {
    }

    public static boolean enabled() {
        return enabled;
    }

    public static boolean suppressVanillaFire() {
        return suppressVanillaFire;
    }

    public static void setSuppressVanillaFire(boolean on) {
        suppressVanillaFire = on;
    }

    public static void setEnabled(boolean on) {
        enabled = on;
        if (!on) {
            MOTES.clear();
        }
    }

    public static void clear() {
        MOTES.clear();
    }

    /** Takes over a particle vanilla is about to create. Returns false to let vanilla have it. */
    public static boolean take(ParticleOptions options, double x, double y, double z, double xd, double yd, double zd) {
        if (suppressVanillaFire) {
            Identifier fireId = BuiltInRegistries.PARTICLE_TYPE.getKey(options.getType());
            if (fireId != null && fireId.getNamespace().equals("minecraft")) {
                switch (fireId.getPath()) {
                    case "flame", "soul_fire_flame", "smoke", "campfire_cosy_smoke", "campfire_signal_smoke" -> {
                        if (EffectManager.hasFlameNear(x, y, z, 2.25)) {
                            return true;
                        }
                    }
                    default -> {
                    }
                }
            }
        }
        if (!enabled) {
            return false;
        }
        Identifier id = BuiltInRegistries.PARTICLE_TYPE.getKey(options.getType());
        if (id == null || !id.getNamespace().equals("minecraft")) {
            return false;
        }
        Motes.Type type = Motes.TYPES.get(id.getPath());
        ClientLevel now = Minecraft.getInstance().level;
        if (type == null || now == null) {
            return false;
        }
        int color = -1;
        V target = null;
        V velocity = new V(xd, yd, zd);
        switch (options) {
            case DustParticleOptions dust -> {
                Vector3f c = dust.getColor();
                color = rgb(c.x(), c.y(), c.z());
            }
            case ColorParticleOption tint -> color = rgb(tint.getRed(), tint.getGreen(), tint.getBlue());
            case BlockParticleOption block -> color = colorOf(now, block.getState(), BlockPos.containing(x, y, z));
            case TrailParticleOption trail -> {
                color = trail.color() & 0xFFFFFF;
                target = v(trail.target());
            }
            case VibrationParticleOption vibration -> target = vibration.getDestination().getPosition(now).map(ArcParticles::v).orElse(null);
            default -> {
            }
        }
        // these carry something other than a speed in the velocity fields
        switch (id.getPath()) {
            case "note", "effect", "entity_effect", "instant_effect", "sweep_attack", "explosion", "explosion_emitter",
                    "angry_villager", "heart", "gust", "small_gust", "gust_emitter_large", "gust_emitter_small" -> velocity = new V(0, 0.02, 0);
            case "portal", "enchant", "nautilus", "vault_connection", "ominous_spawning" -> {
                target = new V(x, y, z);
                MOTES.add(type, new V(x + xd, y + yd, z + zd), V.ZERO, color, 1, target);
                return true;
            }
            default -> {
            }
        }
        MOTES.add(type, new V(x, y, z), velocity, color, 1, target);
        return true;
    }

    /** Adds one of a type by id, in its own color. For previews of types that need options to spawn normally. */
    public static void sample(String id, double x, double y, double z) {
        Motes.Type type = Motes.TYPES.get(id);
        if (type != null) {
            MOTES.add(type, new V(x, y, z), V.ZERO, -1, 1, null);
        }
    }

    /** Takes over the burst of fragments when a block breaks, which vanilla makes without going through a particle type. */
    public static boolean takeBreak(ClientLevel in, BlockPos pos, BlockState state) {
        if (!enabled || state.isAir()) {
            return false;
        }
        int color = colorOf(in, state, pos);
        var random = in.getRandom();
        Motes.Type type = Motes.TYPES.get("block");
        for (int i = 0; i < 36; i++) {
            double fx = random.nextDouble(), fy = random.nextDouble(), fz = random.nextDouble();
            MOTES.add(type, new V(pos.getX() + fx, pos.getY() + fy, pos.getZ() + fz),
                    new V((fx - 0.5) * 0.22, fy * 0.22, (fz - 0.5) * 0.22), color, 1.25, null);
        }
        return true;
    }

    private static int colorOf(ClientLevel in, BlockState state, BlockPos pos) {
        int color = state.getMapColor(in, pos).col;
        return color == 0 ? -1 : color;
    }

    private static int rgb(float r, float g, float b) {
        return (int) (r * 255) << 16 | (int) (g * 255) << 8 | (int) (b * 255);
    }

    private static V v(Vec3 p) {
        return new V(p.x, p.y, p.z);
    }

    public static void tick(Minecraft minecraft) {
        if (minecraft.level != level) {
            level = minecraft.level;
            MOTES.clear();
        }
        if (level == null || minecraft.isPaused() || MOTES.count() == 0) {
            return;
        }
        ClientLevel in = level;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        MOTES.tick((x, y, z) -> {
            cursor.set(x, y, z);
            return !in.getBlockState(cursor).getCollisionShape(in, cursor).isEmpty();
        });
    }

    static boolean any() {
        return MOTES.count() > 0;
    }

    static void draw(Canvas canvas, float partialTick) {
        MOTES.draw(canvas, partialTick);
    }
}
