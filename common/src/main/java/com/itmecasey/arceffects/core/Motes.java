package com.itmecasey.arceffects.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Arc Effects' versions of the vanilla particles. {@link #TYPES} says how each vanilla particle id looks and moves; an
 * instance holds the ones alive right now, moves them once a tick and draws them into a {@link Canvas}.
 */
public final class Motes {
    public enum Look {
        FLAME, SMOKE, SPARK, DOT, DRIP, FALL, SPLAT, BUBBLE, POP, LEAF, FLAKE, HEART, NOTE, RUNE, SHARD, RING, SLASH, BLAST,
        GUST, CROSS, STAR, FIREFLY, TRAIL
    }

    /**
     * @param size radius in blocks
     * @param life ticks
     * @param gravity blocks per tick per tick, downward; negative rises
     * @param drag how much of its speed it keeps each tick
     */
    public record Type(Look look, int color, double size, int life, double gravity, double drag) {
    }

    /** By vanilla particle id, without the namespace. */
    public static final Map<String, Type> TYPES;

    static {
        Map<String, Type> m = new HashMap<>();
        // fire
        put(m, Look.FLAME, 0xFF7A18, 0.085, 22, -0.0008, 0.96, "flame");
        put(m, Look.FLAME, 0xFF7A18, 0.05, 18, -0.0008, 0.96, "small_flame");
        put(m, Look.FLAME, 0x28D8E8, 0.085, 22, -0.0008, 0.96, "soul_fire_flame");
        put(m, Look.FLAME, 0x40E890, 0.085, 22, -0.0008, 0.96, "copper_fire_flame");
        put(m, Look.SPARK, 0xFF8A20, 0.06, 26, 0.02, 0.98, "lava");
        // smoke, steam, gas
        put(m, Look.SMOKE, 0x3C3A38, 0.14, 30, -0.0025, 0.95, "smoke");
        put(m, Look.SMOKE, 0x34312F, 0.28, 44, -0.003, 0.95, "large_smoke");
        put(m, Look.SMOKE, 0xD8D8D8, 0.15, 30, -0.0025, 0.95, "white_smoke");
        put(m, Look.SMOKE, 0x9A9794, 0.42, 120, -0.001, 0.995, "campfire_cosy_smoke");
        put(m, Look.SMOKE, 0x8B8886, 0.48, 200, -0.0012, 0.997, "campfire_signal_smoke");
        put(m, Look.SMOKE, 0xEEF2F5, 0.22, 26, -0.001, 0.92, "poof");
        put(m, Look.SMOKE, 0xF4F7FA, 0.26, 34, -0.0005, 0.94, "cloud");
        put(m, Look.SMOKE, 0x9FD46A, 0.18, 30, -0.001, 0.93, "sneeze");
        put(m, Look.SMOKE, 0xA8B83A, 0.26, 40, -0.001, 0.96, "noxious_gas");
        put(m, Look.SMOKE, 0xA8B83A, 0.55, 70, -0.0004, 0.97, "noxious_gas_cloud");
        put(m, Look.SMOKE, 0xC45CFF, 0.3, 50, -0.0006, 0.96, "dragon_breath");
        put(m, Look.SMOKE, 0xB9A58A, 0.24, 30, 0.002, 0.93, "dust_plume", "dust_pillar");
        put(m, Look.SMOKE, 0x15141C, 0.26, 40, 0.001, 0.93, "squid_ink");
        put(m, Look.SMOKE, 0x2FE0C8, 0.26, 40, 0.001, 0.93, "glow_squid_ink");
        // explosions and wind
        put(m, Look.BLAST, 0xFF7A18, 0.9, 22, 0, 0.9, "explosion");
        put(m, Look.BLAST, 0xFF7A18, 2.0, 40, 0, 0.9, "explosion_emitter");
        put(m, Look.BLAST, 0xFFFFFF, 1.6, 10, 0, 0.9, "flash");
        put(m, Look.GUST, 0xCFE8F0, 0.8, 16, 0, 0.9, "gust");
        put(m, Look.GUST, 0xCFE8F0, 0.35, 12, 0, 0.9, "small_gust");
        put(m, Look.GUST, 0xCFE8F0, 1.8, 22, 0, 0.9, "gust_emitter_large");
        put(m, Look.GUST, 0xCFE8F0, 1.1, 18, 0, 0.9, "gust_emitter_small");
        put(m, Look.RING, 0x35E0E8, 1.3, 16, 0, 0.98, "sonic_boom");
        put(m, Look.RING, 0x2FC8D8, 0.9, 28, -0.004, 0.99, "shriek");
        put(m, Look.RING, 0x8FE8D8, 2.2, 36, 0, 0.9, "elder_guardian");
        // water
        put(m, Look.DRIP, 0x3F9BFF, 0.04, 40, 0, 0.9, "dripping_water", "dripping_dripstone_water");
        put(m, Look.FALL, 0x3F9BFF, 0.04, 50, 0.025, 0.99, "falling_water", "falling_dripstone_water");
        put(m, Look.FALL, 0xA8D8FF, 0.022, 22, 0.05, 0.99, "rain");
        put(m, Look.FALL, 0x7FC0FF, 0.035, 18, 0.03, 0.97, "splash");
        put(m, Look.FALL, 0x9AD0FF, 0.03, 18, 0.02, 0.95, "fishing");
        put(m, Look.FALL, 0xD9F2E0, 0.04, 24, 0.03, 0.98, "spit");
        put(m, Look.BUBBLE, 0xA9E0FF, 0.055, 26, -0.004, 0.9, "bubble");
        put(m, Look.BUBBLE, 0xA9E0FF, 0.06, 34, -0.008, 0.93, "bubble_column_up");
        put(m, Look.BUBBLE, 0x8CC8FF, 0.06, 34, 0.006, 0.93, "current_down");
        put(m, Look.BUBBLE, 0xD8E060, 0.065, 30, -0.004, 0.92, "sulfur_bubbles");
        put(m, Look.POP, 0xCDEFFF, 0.13, 8, 0, 0.9, "bubble_pop");
        put(m, Look.DOT, 0x6FA8D8, 0.025, 50, 0, 0.98, "underwater");
        put(m, Look.DOT, 0x7FD8FF, 0.035, 40, 0, 0.96, "dolphin");
        put(m, Look.RUNE, 0x6FE8F0, 0.1, 40, 0, 0.97, "nautilus");
        put(m, Look.FALL, 0xD8F4FF, 0.07, 36, 0.018, 0.985, "geyser", "geyser_plume");
        put(m, Look.SMOKE, 0xE8F6FF, 0.45, 40, -0.003, 0.95, "geyser_base", "geyser_poof");
        // lava, honey, other drips
        put(m, Look.DRIP, 0xFF7A10, 0.045, 50, 0, 0.9, "dripping_lava", "dripping_dripstone_lava");
        put(m, Look.FALL, 0xFF7A10, 0.045, 60, 0.02, 0.99, "falling_lava", "falling_dripstone_lava");
        put(m, Look.SPLAT, 0xFF7A10, 0.2, 24, 0, 0.9, "landing_lava");
        put(m, Look.DRIP, 0xF2A91E, 0.048, 70, 0, 0.9, "dripping_honey");
        put(m, Look.FALL, 0xF2A91E, 0.048, 70, 0.008, 0.99, "falling_honey");
        put(m, Look.SPLAT, 0xF2A91E, 0.2, 34, 0, 0.9, "landing_honey");
        put(m, Look.FALL, 0xFFD84A, 0.035, 50, 0.007, 0.99, "falling_nectar");
        put(m, Look.DRIP, 0x9A3CFF, 0.045, 60, 0, 0.9, "dripping_obsidian_tear");
        put(m, Look.FALL, 0x9A3CFF, 0.045, 70, 0.012, 0.99, "falling_obsidian_tear");
        put(m, Look.SPLAT, 0x9A3CFF, 0.2, 30, 0, 0.9, "landing_obsidian_tear");
        put(m, Look.FALL, 0x8FD84A, 0.04, 60, 0.006, 0.99, "falling_spore_blossom");
        // sparks and hits
        put(m, Look.STAR, 0xFFE27A, 0.11, 14, 0.006, 0.9, "crit");
        put(m, Look.STAR, 0x8FE8FF, 0.11, 16, 0.004, 0.9, "enchanted_hit");
        put(m, Look.CROSS, 0xE8203A, 0.12, 20, 0.006, 0.9, "damage_indicator");
        put(m, Look.CROSS, 0xFF3020, 0.14, 20, -0.001, 0.92, "angry_villager");
        put(m, Look.SLASH, 0xF0F8FF, 1.0, 9, 0, 0.9, "sweep_attack");
        put(m, Look.SPARK, 0xFFF0A0, 0.04, 36, 0.008, 0.96, "firework");
        put(m, Look.SPARK, 0x70D8FF, 0.04, 14, 0.004, 0.9, "electric_spark");
        put(m, Look.STAR, 0xFFC060, 0.09, 18, 0.003, 0.92, "wax_on");
        put(m, Look.STAR, 0xF0F4F8, 0.09, 18, 0.003, 0.92, "wax_off");
        put(m, Look.STAR, 0x50E8B0, 0.09, 18, 0.003, 0.92, "scrape");
        put(m, Look.STAR, 0xC8F060, 0.08, 20, 0.002, 0.92, "egg_crack");
        // glows and floating lights
        put(m, Look.DOT, 0xF4ECFF, 0.06, 56, 0.001, 0.97, "end_rod");
        put(m, Look.DOT, 0x70FFE0, 0.055, 40, 0, 0.96, "glow");
        put(m, Look.DOT, 0x50F060, 0.06, 26, -0.001, 0.94, "happy_villager", "composter");
        put(m, Look.DOT, 0xFFD84A, 0.055, 30, -0.001, 0.94, "pause_mob_growth");
        put(m, Look.DOT, 0x60F0A0, 0.055, 30, -0.001, 0.94, "reset_mob_growth");
        put(m, Look.DOT, 0xB050FF, 0.055, 40, 0, 0.94, "portal", "reverse_portal");
        put(m, Look.DOT, 0x9A8AA0, 0.022, 50, 0, 0.98, "mycelium");
        put(m, Look.DOT, 0xC8C0BC, 0.026, 70, 0.0008, 0.99, "ash", "white_ash");
        put(m, Look.DOT, 0xE83A50, 0.032, 70, 0, 0.99, "crimson_spore");
        put(m, Look.DOT, 0x30D8C0, 0.032, 70, 0, 0.99, "warped_spore");
        put(m, Look.DOT, 0x70C850, 0.032, 80, 0.0004, 0.99, "spore_blossom_air");
        put(m, Look.FIREFLY, 0xE8FF60, 0.06, 90, 0, 0.98, "firefly");
        put(m, Look.TRAIL, 0x40E8E0, 0.07, 40, 0, 1, "vibration", "trail", "vault_connection");
        put(m, Look.DOT, 0xFF9A30, 0.07, 30, -0.002, 0.95, "trial_spawner_detection");
        put(m, Look.DOT, 0x40E8D8, 0.07, 30, -0.002, 0.95, "trial_spawner_detection_ominous");
        put(m, Look.DOT, 0x60F0E0, 0.06, 36, 0, 0.95, "ominous_spawning");
        // magic
        put(m, Look.RUNE, 0xB890FF, 0.09, 40, 0, 0.96, "enchant");
        put(m, Look.RUNE, 0xD0A8FF, 0.1, 30, -0.002, 0.94, "effect", "entity_effect");
        put(m, Look.STAR, 0xF8E8FF, 0.11, 20, -0.002, 0.93, "instant_effect");
        put(m, Look.RUNE, 0xD040FF, 0.1, 30, -0.002, 0.94, "witch");
        put(m, Look.RUNE, 0xD84030, 0.1, 34, -0.002, 0.94, "raid_omen");
        put(m, Look.RUNE, 0x40D8C8, 0.1, 34, -0.002, 0.94, "trial_omen");
        put(m, Look.RUNE, 0x8FA060, 0.1, 30, -0.002, 0.94, "infested");
        put(m, Look.STAR, 0xFFD040, 0.11, 46, 0.006, 0.96, "totem_of_undying");
        put(m, Look.FLAME, 0x50E8F0, 0.11, 34, -0.0015, 0.96, "soul");
        put(m, Look.FLAME, 0x20C8D8, 0.11, 40, -0.001, 0.96, "sculk_soul");
        put(m, Look.DOT, 0x20D8E0, 0.09, 24, 0, 0.94, "sculk_charge");
        put(m, Look.POP, 0x40F0F0, 0.22, 12, 0, 0.9, "sculk_charge_pop");
        // shapes
        put(m, Look.HEART, 0xFF2848, 0.15, 24, -0.0015, 0.92, "heart");
        put(m, Look.NOTE, 0x50FF80, 0.14, 26, -0.0015, 0.92, "note");
        put(m, Look.FLAKE, 0xE8F6FF, 0.07, 60, 0.0035, 0.96, "snowflake");
        put(m, Look.LEAF, 0xF4A8C8, 0.09, 140, 0.0022, 0.97, "cherry_leaves");
        put(m, Look.LEAF, 0xB8B8B0, 0.09, 140, 0.0022, 0.97, "pale_oak_leaves");
        put(m, Look.LEAF, 0xD83828, 0.09, 140, 0.0022, 0.97, "red_poplar_leaves");
        put(m, Look.LEAF, 0xF08020, 0.09, 140, 0.0022, 0.97, "orange_poplar_leaves");
        put(m, Look.LEAF, 0xF0D030, 0.09, 140, 0.0022, 0.97, "yellow_poplar_leaves");
        put(m, Look.LEAF, 0x60A838, 0.09, 140, 0.0022, 0.97, "tinted_leaves");
        // debris
        put(m, Look.SHARD, 0x9A9A9A, 0.06, 30, 0.035, 0.98, "block", "block_crumble", "item");
        put(m, Look.CROSS, 0xFF3030, 0.3, 60, 0, 0.9, "block_marker");
        put(m, Look.SHARD, 0xC8B888, 0.04, 50, 0.008, 0.97, "falling_dust");
        put(m, Look.SHARD, 0x70D060, 0.06, 26, 0.03, 0.98, "item_slime");
        put(m, Look.SHARD, 0xE8E8E8, 0.05, 26, 0.03, 0.98, "item_cobweb");
        put(m, Look.SHARD, 0xF4FAFF, 0.055, 26, 0.03, 0.98, "item_snowball");
        put(m, Look.SHARD, 0xC8D840, 0.06, 28, 0.03, 0.98, "sulfur_cube_goo");
        put(m, Look.DOT, 0xFF2020, 0.055, 26, 0, 0.94, "dust", "dust_color_transition");
        TYPES = Collections.unmodifiableMap(m);
    }

    private static void put(Map<String, Type> m, Look look, int color, double size, int life, double gravity, double drag, String... ids) {
        for (String id : ids) {
            m.put(id, new Type(look, color, size, life, gravity, drag));
        }
    }

    /** Whether there is a block in the way at a point; drips and debris stop on it. */
    @FunctionalInterface
    public interface Solid {
        boolean at(double x, double y, double z);
    }

    private static final class Mote {
        Type type;
        int color;
        V pos, last, vel, target;
        int age, life;
        double size, phase;
        boolean landed;
    }

    private static final int MAX = 2500;
    private final List<Mote> alive = new ArrayList<>();
    private final Random random = new Random();

    public int count() {
        return alive.size();
    }

    public void clear() {
        alive.clear();
    }

    /**
     * Adds one particle.
     *
     * @param color the color to draw it in, or -1 for the type's own
     * @param target where a trail particle travels to, otherwise null
     */
    public void add(Type type, V pos, V vel, int color, double scale, V target) {
        if (alive.size() >= MAX) {
            return;
        }
        Mote p = new Mote();
        p.type = type;
        p.color = color < 0 ? type.color : color;
        p.pos = p.last = pos;
        p.vel = vel;
        p.target = target;
        p.life = Math.max(4, (int) (type.life * (0.75 + 0.5 * random.nextDouble())));
        p.size = type.size * scale * (0.8 + 0.4 * random.nextDouble());
        p.phase = random.nextDouble() * 100;
        if (type.look == Look.NOTE) {
            p.color = java.awt.Color.HSBtoRGB(random.nextFloat(), 0.75f, 1f) & 0xFFFFFF;
            p.vel = new V(0, 0.05, 0);
        }
        alive.add(p);
    }

    public void tick(Solid solid) {
        for (Iterator<Mote> it = alive.iterator(); it.hasNext();) {
            Mote p = it.next();
            if (++p.age >= p.life) {
                it.remove();
                continue;
            }
            p.last = p.pos;
            if (p.landed || p.type.look == Look.DRIP) {
                continue;
            }
            if (p.target != null) {
                p.pos = p.pos.lerp(p.target, 1.0 / Math.max(1, p.life - p.age));
                continue;
            }
            p.vel = p.vel.mul(p.type.drag).add(0, -p.type.gravity, 0);
            V next = p.pos.add(p.vel);
            Look look = p.type.look;
            if ((look == Look.FALL || look == Look.SHARD || look == Look.SPARK) && solid.at(next.x(), next.y(), next.z())) {
                p.landed = true;
                p.life = Math.min(p.life, p.age + 7);
                continue;
            }
            p.pos = next;
        }
    }

    public void draw(Canvas g, float partial) {
        V cam = g.camera();
        for (Mote p : alive) {
            V at = p.last.lerp(p.pos, partial);
            V view = at.sub(cam);
            double dist = view.len();
            if (dist < 0.2 || dist > 96 || !g.inView(view, p.size)) {
                continue;
            }
            double age = p.age + partial, t = Math.min(1, age / p.life);
            double a = Ctx.smooth(age / 2) * Ctx.smooth((1 - t) / 0.35);
            V right = view.cross(V.UP);
            right = right.len() < 1e-6 ? view.side() : right.norm();
            draw(g, p, at, right, right.cross(view).norm(), age, t, a);
        }
    }

    private static void draw(Canvas g, Mote p, V at, V right, V up, double age, double t, double a) {
        int c = p.color;
        double s = p.size;
        switch (p.type.look) {
            case FLAME -> {
                double h = s * 3 * (1 - 0.5 * t), sway = s * 0.7 * Math.sin(age * 0.45 + p.phase);
                List<V> spine = new ArrayList<>(7);
                for (int k = 0; k <= 6; k++) {
                    double u = k / 6.0;
                    spine.add(at.add(right.mul(sway * u * u)).add(0, h * (u - 0.2), 0));
                }
                double w = s * (1 - 0.55 * t);
                g.line(g.shade, spine, u -> w * (1 - 0.9 * u), c, u -> a * 0.65 * (1 - u));
                g.line(g.glow, spine, u -> w * 1.8 * (1 - 0.9 * u), Colors.flameDeep(c), u -> a * 0.4 * (1 - u));
                g.line(g.glow, spine, u -> w * (1 - 0.9 * u), c, u -> a * 0.75 * (1 - u));
                g.line(g.glow, spine.subList(0, 4), u -> w * 0.5 * (1 - 0.8 * u), Colors.flameLight(c, 0xFFE060, 0.75), u -> a * (1 - u));
            }
            case SMOKE -> g.puff(g.shade, at, s * (0.6 + 1.1 * t), c, Colors.mix(c, 0x000000, 0.35), a * 0.36, p.phase + age * 0.03);
            case SPARK -> {
                V tail = at.sub(p.vel.mul(1.8)).add(0, -0.001, 0);
                int col = Colors.mix(c, Colors.flameDeep(c), t);
                g.line(g.glow, List.of(at, tail), u -> s * 0.6 * (1 - 0.7 * u), col, u -> a * (1 - u));
                g.orb(at, s * 3.5, col, a * 0.55);
            }
            case DOT -> {
                double tw = 0.8 + 0.2 * Math.sin(age * 0.5 + p.phase);
                g.orb(g.shade, at, s * 2, Colors.deep(c), a * 0.22);
                g.orb(at, s * 4 * tw, Colors.deep(c), a * 0.4);
                g.orb(at, s * 1.6, c, a * 0.85);
                g.orb(at, s * 0.7, Colors.hot(c), a);
            }
            case FIREFLY -> {
                double blink = Math.pow(0.5 + 0.5 * Math.sin(age * 0.16 + p.phase), 2);
                V pos = at.add(0.18 * Math.sin(age * 0.05 + p.phase), 0.12 * Math.sin(age * 0.071 + p.phase * 2), 0.18 * Math.cos(age * 0.043 + p.phase));
                g.orb(pos, s * 6, Colors.deep(c), a * 0.45 * blink);
                g.orb(pos, s * 1.4, Colors.hot(c), a * (0.15 + 0.85 * blink));
            }
            case DRIP -> {
                double grow = Ctx.smooth(t * 1.4);
                List<V> body = List.of(at.add(0, -s * 2.4 * grow, 0), at.add(0, -s * grow, 0), at);
                double vis = Ctx.smooth(age / 2);
                g.line(g.shade, body, u -> s * grow * (1 - 0.7 * u), c, u -> vis * 0.85);
                g.line(g.glow, body, u -> s * grow * (1 - 0.7 * u), c, u -> vis * 0.6);
                g.orb(body.get(0), s * 0.8 * grow, Colors.hot(c), vis * 0.9);
            }
            case FALL -> {
                if (p.landed) {
                    double e = Math.min(1, t * 2);
                    g.ring(at, new V(1, 0, 0), new V(0, 0, 1), s * (1 + 5 * e), s * 0.8, Colors.mix(c, 0xFFFFFF, 0.4), a * 0.85);
                } else {
                    double stretch = s * 2 + Math.min(0.45, p.vel.len() * 1.6);
                    V dir = p.vel.len() < 1e-4 ? V.UP.mul(-1) : p.vel.norm();
                    List<V> body = List.of(at, at.sub(dir.mul(stretch * 0.5)), at.sub(dir.mul(stretch)));
                    g.line(g.shade, body, u -> s * (1 - 0.75 * u), c, u -> a * 0.85 * (1 - 0.6 * u));
                    g.line(g.glow, body, u -> s * (1 - 0.75 * u), c, u -> a * 0.7 * (1 - 0.7 * u));
                    g.orb(at, s * 0.85, Colors.hot(c), a * 0.9);
                }
            }
            case SPLAT -> {
                double e = 1 - Math.pow(1 - t, 3);
                V x = new V(1, 0, 0), z = new V(0, 0, 1);
                g.ring(at, x, z, s * (0.4 + 1.6 * e), s * 0.4, c, a * 0.8);
                g.ring(at, x, z, s * (0.2 + 0.7 * e), s * 0.3, Colors.hot(c), a * 0.6);
            }
            case BUBBLE -> {
                V pos = at.add(right.mul(s * 0.5 * Math.sin(age * 0.3 + p.phase)));
                g.ring(pos, right, up, s, s * 0.34, c, a * 0.95);
                g.orb(g.shade, pos, s * 1.1, Colors.deep(c), a * 0.22);
                g.orb(pos.add(up.mul(s * 0.4)).sub(right.mul(s * 0.35)), s * 0.38, 0xFFFFFF, a);
            }
            case POP -> {
                double e = 1 - Math.pow(1 - t, 3);
                g.ring(at, right, up, s * e, s * 0.2, c, a * (1 - t));
                for (int k = 0; k < 6; k++) {
                    V d = right.mul(Math.cos(k * 1.047)).add(up.mul(Math.sin(k * 1.047)));
                    g.orb(at.add(d.mul(s * 1.25 * e)), s * 0.2, Colors.hot(c), a * (1 - t));
                }
            }
            case LEAF -> {
                double spin = age * 0.07 + p.phase, flip = 0.25 + 0.75 * Math.abs(Math.sin(age * 0.11 + p.phase));
                V u = right.mul(Math.cos(spin)).add(up.mul(Math.sin(spin))), v = up.mul(Math.cos(spin)).sub(right.mul(Math.sin(spin)));
                V pos = at.add(right.mul(0.16 * Math.sin(age * 0.06 + p.phase)));
                V tip = pos.add(u.mul(s)), tail = pos.sub(u.mul(s)), l = pos.add(v.mul(s * 0.55 * flip)), r = pos.sub(v.mul(s * 0.55 * flip));
                g.shadeFace(tip, l, tail, r, c, a, a * 0.9, a, a * 0.9);
                g.face(tip, l, tail, r, c, a * 0.22, a * 0.22, a * 0.22, a * 0.22);
                g.line(g.shade, List.of(tip, tail), x -> s * 0.07, Colors.mix(c, 0x000000, 0.35), x -> a * 0.8);
            }
            case FLAKE -> {
                double spin = age * 0.03 + p.phase;
                for (int k = 0; k < 3; k++) {
                    V d = right.mul(Math.cos(spin + k * 1.047)).add(up.mul(Math.sin(spin + k * 1.047))).mul(s);
                    g.line(g.shade, List.of(at.sub(d), at.add(d)), x -> s * 0.17, 0x9CC8E8, x -> a * 0.6);
                    g.line(g.glow, List.of(at.sub(d), at.add(d)), x -> s * 0.14, c, x -> a);
                }
                g.orb(at, s * 1.6, c, a * 0.3);
            }
            case HEART -> {
                double pop = s * (0.6 + 0.4 * Ctx.smooth(age / 5)) * (1 + 0.08 * Math.sin(age * 0.55));
                V prev = null;
                for (int k = 0; k <= 28; k++) {
                    double ang = 2 * Math.PI * k / 28;
                    double hx = 16 * Math.pow(Math.sin(ang), 3) / 16, hy = (13 * Math.cos(ang) - 5 * Math.cos(2 * ang) - 2 * Math.cos(3 * ang) - Math.cos(4 * ang)) / 16;
                    V q = at.add(right.mul(hx * pop)).add(up.mul(hy * pop));
                    if (prev != null) {
                        g.shadeFace(at, prev, q, at, c, a * 0.95, a * 0.85, a * 0.85, a * 0.95);
                        g.face(at, prev, q, at, Colors.mix(c, 0xFFFFFF, 0.25), a * 0.4, a * 0.1, a * 0.1, a * 0.4);
                    }
                    prev = q;
                }
                g.orb(at, pop * 2.3, c, a * 0.28);
            }
            case NOTE -> {
                V head = at.add(right.mul(s * 0.25 * Math.sin(age * 0.3 + p.phase))), top = head.add(right.mul(s * 0.4)).add(up.mul(s * 1.5));
                List<V> stem = List.of(head.add(right.mul(s * 0.4)), top, top.add(right.mul(s * 0.55)).sub(up.mul(s * 0.55)));
                g.line(g.shade, stem, x -> s * 0.19, Colors.deep(c), x -> a * 0.75);
                g.line(g.glow, stem, x -> s * 0.14, c, x -> a);
                g.orb(g.shade, head, s * 0.75, Colors.deep(c), a * 0.6);
                g.orb(head, s * 0.62, c, a);
                g.orb(head, s * 2.2, c, a * 0.25);
            }
            case RUNE -> {
                Random r = new Random((long) (p.phase * 1000));
                double spin = 0.25 * Math.sin(age * 0.09 + p.phase);
                V u = right.mul(Math.cos(spin)).add(up.mul(Math.sin(spin))), v = up.mul(Math.cos(spin)).sub(right.mul(Math.sin(spin)));
                List<V> glyph = new ArrayList<>();
                for (int k = 0; k < 4; k++) {
                    glyph.add(at.add(u.mul((r.nextInt(3) - 1) * s)).add(v.mul((1 - k * 0.667) * s)));
                }
                g.stroke(glyph, c, x -> s * 0.15, x -> a);
                g.orb(at, s * 2.4, Colors.deep(c), a * 0.28);
            }
            case SHARD -> {
                double spin = p.landed ? p.phase : age * 0.25 + p.phase, k = s * (p.landed ? 0.8 : 1);
                V u = right.mul(Math.cos(spin)).add(up.mul(Math.sin(spin))).mul(k), v = up.mul(Math.cos(spin)).sub(right.mul(Math.sin(spin))).mul(k * 0.7);
                g.shadeFace(at.add(u), at.add(v), at.sub(u), at.sub(v), c, a, a, a, a);
                g.face(at.add(u), at.add(v), at.sub(u), at.sub(v), Colors.mix(c, 0xFFFFFF, 0.4), a * 0.3, a * 0.1, a * 0.02, a * 0.1);
            }
            case RING -> {
                double e = 1 - Math.pow(1 - t, 3);
                for (int k = 0; k < 3; k++) {
                    double rr = s * e * (1 - k * 0.27);
                    g.ring(at, right, up, rr, s * 0.14, Colors.deep(c), a * (1 - t) * 0.5);
                    g.ring(at, right, up, rr, s * 0.045, Colors.hot(c), a * (1 - t));
                }
            }
            case SLASH -> {
                List<V> arc = new ArrayList<>(21);
                double head = -1.2 + 2.9 * Math.min(1, t * 1.5);
                for (int k = 0; k <= 20; k++) {
                    double ang = head - 1.7 * k / 20;
                    arc.add(at.add(right.mul(Math.sin(ang) * s)).add(up.mul(Math.cos(ang) * s * 0.55)));
                }
                g.stroke(arc, c, x -> s * 0.11 * (1 - x), x -> a * (1 - x));
            }
            case BLAST -> {
                double e = 1 - Math.pow(1 - t, 3);
                g.orb(at, s * 2.4, c, a * Math.pow(1 - t, 3) * 0.8);
                Random r = new Random((long) (p.phase * 1000));
                int white = Colors.flameWhite(c, 0xFFF6C8), light = Colors.flameLight(c, 0xFFE060, 0.7), deep = Colors.flameDeep(c);
                for (int k = 0; k < 16; k++) {
                    V d = new V(r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1).mul(s * 0.75 * e);
                    int inner = t < 0.3 ? Colors.mix(white, light, t / 0.3) : Colors.mix(light, c, (t - 0.3) / 0.7);
                    g.puff(g.shade, at.add(d), s * (0.3 + 0.35 * e), inner, Colors.mix(c, deep, t), a * 0.8 * (1 - t), k + t * 3);
                    g.puff(g.glow, at.add(d), s * 0.3, inner, c, a * 0.3 * (1 - t), k);
                }
            }
            case GUST -> {
                double e = 1 - Math.pow(1 - t, 2);
                for (int k = 0; k < 4; k++) {
                    List<V> arm = new ArrayList<>(17);
                    for (int i = 0; i <= 16; i++) {
                        double u = i / 16.0, ang = k * 1.571 + u * 2.4 + t * 4, rad = s * (0.15 + 0.85 * u) * (0.35 + 0.65 * e);
                        arm.add(at.add(right.mul(Math.cos(ang) * rad)).add(up.mul(Math.sin(ang) * rad)));
                    }
                    g.stroke(arm, c, x -> s * 0.07 * Math.sin(Math.PI * (0.1 + 0.8 * x)), x -> a * (1 - t) * Math.sin(Math.PI * x));
                }
            }
            case CROSS -> {
                double pop = s * (0.6 + 0.4 * Ctx.smooth(age / 4));
                for (int k = -1; k <= 1; k += 2) {
                    V d = right.add(up.mul(k)).mul(pop * 0.8);
                    g.stroke(Paths.line(at.sub(d), at.add(d), 4), c, x -> pop * 0.2, x -> a);
                }
            }
            case STAR -> {
                double pop = s * (0.7 + 0.5 * Math.sin(Math.min(1, t * 1.6) * Math.PI)), spin = p.phase + age * 0.04;
                for (int k = 0; k < 2; k++) {
                    V d = right.mul(Math.cos(spin + k * 1.571)).add(up.mul(Math.sin(spin + k * 1.571))).mul(pop * 1.3);
                    g.stroke(Paths.line(at.sub(d), at.add(d), 6), c, x -> pop * 0.17 * Math.sin(Math.PI * x), x -> a * Math.sin(Math.PI * x));
                }
                g.spark(at, pop * 1.1, c, a * 0.8);
            }
            case TRAIL -> {
                V back = p.target == null ? at : at.lerp(p.pos.sub(p.target).norm().add(at), 0.55);
                g.stroke(Paths.line(at, back, 6), c, x -> s * 0.6 * (1 - x), x -> a * (1 - x));
                g.spark(at, s * 3, c, a);
            }
        }
    }
}
