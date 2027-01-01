package com.itmecasey.arceffects.script;

import com.itmecasey.arceffects.core.Catalog;
import com.itmecasey.arceffects.core.Clouds;
import com.itmecasey.arceffects.core.Paths;
import com.itmecasey.arceffects.core.Spec;
import com.itmecasey.arceffects.core.Styles;
import com.itmecasey.arceffects.core.Tune;
import java.util.HashSet;
import java.util.Set;

/** One checked entry of an effect's {@code layers}: what happens, where, and when. */
public final class Layer {
    public enum Kind {
        VISUAL, SOUND, SCREEN, DAMAGE, FIRE, KNOCKBACK, HEAL, POTION, BREAK_BLOCKS, CLOUDS;

        /** Whether this changes the game rather than only how it looks and sounds. */
        public boolean gameplay() {
            return this == DAMAGE || this == FIRE || this == KNOCKBACK || this == HEAL || this == POTION || this == BREAK_BLOCKS;
        }
    }

    public static final int MAX_AT = 12_000, MAX_LIFE = 72_000, MAX_REPEATS = 256;
    public static final double MAX_ACTION_RADIUS = 32, MAX_BREAK_RADIUS = 8;

    public final Kind kind;
    public final int at, times, every;
    public final double scatter;
    public final Pos from;
    /** The second anchor of a visual, or null if it has none. */
    public final Pos to;
    /** What a visual draws; null for every other kind. */
    public final Spec spec;
    /** A sound id, a damage type id, a status effect id, or a cloud style. */
    public final String id;
    /** Who an action or screen effect reaches: self, target or nearby. */
    public final String who;
    public final double radius;
    public final boolean includeSelf, drop;
    /** Fire, potion and screen duration. */
    public final int ticks;
    public final int amplifier, flash;
    /** Damage, healing, or knockback strength. */
    public final float amount;
    public final float up, maxHardness, volume, pitch;
    public final float shake, recoil, fov, flashAmount;

    private Layer(Builder s) {
        kind = s.kind;
        at = s.at;
        times = s.times;
        every = s.every;
        scatter = s.scatter;
        from = s.from;
        to = s.to;
        spec = s.spec;
        id = s.id;
        who = s.who;
        radius = s.radius;
        includeSelf = s.includeSelf;
        drop = s.drop;
        ticks = s.ticks;
        amplifier = s.amplifier;
        flash = s.flash;
        amount = s.amount;
        up = s.up;
        maxHardness = s.maxHardness;
        volume = s.volume;
        pitch = s.pitch;
        shake = s.shake;
        recoil = s.recoil;
        fov = s.fov;
        flashAmount = s.flashAmount;
    }

    private static final class Builder {
        Kind kind;
        int at, times = 1, every = 10, ticks, amplifier, flash = -1;
        double scatter, radius;
        Pos from = Pos.ORIGIN, to;
        Spec spec;
        String id = "", who = "";
        boolean includeSelf, drop;
        float amount, up, maxHardness, volume = 1, pitch = 1, shake, recoil, fov, flashAmount;
    }

    private static final Set<String> TIMING = Set.of("type", "at", "repeat", "scatter", "from");
    private static final Set<String> VISUAL = Set.of("to", "color", "width", "radius", "intensity", "speed", "count", "life", "light",
            "sound", "colors", "taper", "power", "strength", "sparks", "draw_on", "flicker", "pulse", "orbs", "end_glow", "source_glow");
    private static final Set<String> TYPES = Set.of("preset", "beam", "bolt", "puffs", "sparks", "ring", "orb", "light",
            "sound", "screen", "damage", "fire", "knockback", "heal", "potion", "break_blocks", "clouds");
    private static final Set<String> WHO = Set.of("self", "target", "nearby");
    /** Presets that run from one point to another, so without a "from" and "to" they go from the hand to the origin. */
    private static final Set<String> BEAM_LIKE = Set.of("bullet", "pulse", "chain", "drill", "drill_fan", "rifle", "rifle_jump");

    /** Whether a preset runs from one point to another, as beams do. */
    public static boolean beamLike(String preset) {
        return BEAM_LIKE.contains(preset) || (Catalog.presets().containsKey(preset) && Catalog.preset(preset).effect().equals("beam"));
    }

    private static Set<String> with(Set<String> base, String... more) {
        Set<String> out = new HashSet<>(base);
        out.addAll(TIMING);
        out.addAll(Set.of(more));
        return out;
    }

    static Layer read(String path, Object value) {
        Fields f = new Fields(path, value);
        String type = f.choice("type", f.has("preset") ? "preset" : null, TYPES);
        if (type == null) {
            throw new Problem(path, "a layer needs a \"type\" (or a \"preset\"); the types are " + Fields.sorted(TYPES));
        }
        Builder s = new Builder();
        s.at = f.whole("at", 0, 0, MAX_AT);
        s.scatter = f.number("scatter", 0, 0, 128);
        if (f.has("repeat")) {
            Fields r = new Fields(path + ".repeat", f.raw("repeat"));
            r.only(Set.of("times", "every"));
            s.times = r.whole("times", 1, 1, MAX_REPEATS);
            s.every = r.whole("every", 10, 1, MAX_AT);
            if (s.at + (long) (s.times - 1) * s.every > MAX_AT) {
                throw r.bad("times", "the last repeat would start after tick " + MAX_AT);
            }
        }
        switch (type) {
            case "preset", "beam", "bolt", "puffs", "sparks", "ring", "orb", "light" -> visual(type, f, s);
            case "sound" -> {
                f.only(with(Set.of(), "sound", "volume", "pitch"));
                s.kind = Kind.SOUND;
                s.id = f.id("sound", null);
                if (s.id == null) {
                    throw f.bad("sound", "a sound layer needs the id of a sound event, such as \"minecraft:entity.generic.explode\"");
                }
                s.volume = (float) f.number("volume", 1, 0, 64);
                s.pitch = (float) f.number("pitch", 1, 0.5, 2);
                s.from = Pos.read(f, "from", Pos.ORIGIN);
            }
            case "screen" -> {
                f.only(with(Set.of(), "shake", "recoil", "fov", "flash", "flash_amount", "life", "radius", "who"));
                s.kind = Kind.SCREEN;
                s.shake = (float) f.number("shake", 0, 0, 45);
                s.recoil = (float) f.number("recoil", 0, -90, 90);
                s.fov = (float) f.number("fov", 0, -90, 90);
                s.flash = f.color("flash", -1);
                s.flashAmount = (float) f.number("flash_amount", 1, 0, 1);
                s.ticks = f.whole("life", 12, 1, 1200);
                s.who = f.choice("who", "nearby", WHO);
                s.radius = f.number("radius", 16, 0, 256);
                s.from = Pos.read(f, "from", Pos.ORIGIN);
                if (s.shake == 0 && s.recoil == 0 && s.fov == 0 && s.flash < 0) {
                    throw new Problem(path, "a screen layer needs at least one of shake, recoil, fov or flash");
                }
            }
            case "damage" -> {
                f.only(with(Set.of(), "amount", "radius", "who", "include_self", "damage_type"));
                s.kind = Kind.DAMAGE;
                area(f, s, "nearby", 3);
                s.amount = (float) required(f, "amount", 0, 1000);
                s.id = f.id("damage_type", "minecraft:magic");
            }
            case "fire" -> {
                f.only(with(Set.of(), "seconds", "radius", "who", "include_self"));
                s.kind = Kind.FIRE;
                area(f, s, "nearby", 3);
                s.ticks = (int) Math.round(required(f, "seconds", 0, 3600) * 20);
            }
            case "knockback" -> {
                f.only(with(Set.of(), "strength", "up", "radius", "who", "include_self"));
                s.kind = Kind.KNOCKBACK;
                area(f, s, "nearby", 3);
                s.amount = (float) required(f, "strength", -10, 10);
                s.up = (float) f.number("up", 0.35, -10, 10);
            }
            case "heal" -> {
                f.only(with(Set.of(), "amount", "radius", "who", "include_self"));
                s.kind = Kind.HEAL;
                area(f, s, "self", 3);
                s.amount = (float) required(f, "amount", 0, 1000);
            }
            case "potion" -> {
                f.only(with(Set.of(), "effect", "seconds", "amplifier", "radius", "who", "include_self"));
                s.kind = Kind.POTION;
                area(f, s, "nearby", 3);
                s.id = f.id("effect", null);
                if (s.id == null) {
                    throw f.bad("effect", "a potion layer needs the id of a status effect, such as \"minecraft:slowness\"");
                }
                s.ticks = (int) Math.round(required(f, "seconds", 0, 72_000) * 20);
                s.amplifier = f.whole("amplifier", 0, 0, 255);
            }
            case "break_blocks" -> {
                f.only(with(Set.of(), "radius", "max_hardness", "drop"));
                s.kind = Kind.BREAK_BLOCKS;
                s.radius = f.number("radius", 1.5, 0, MAX_BREAK_RADIUS);
                s.maxHardness = (float) f.number("max_hardness", 5, 0, 1000);
                s.drop = f.flag("drop", true);
                s.from = Pos.read(f, "from", Pos.ORIGIN);
            }
            default -> {
                f.only(with(Set.of(), "style", "radius", "who"));
                s.kind = Kind.CLOUDS;
                Set<String> styles = new HashSet<>(Clouds.PRESETS.keySet());
                styles.add("off");
                s.id = f.choice("style", null, styles);
                if (s.id == null) {
                    throw f.bad("style", "a clouds layer needs a style, one of " + Fields.sorted(styles));
                }
                s.who = f.choice("who", "nearby", WHO);
                s.radius = f.number("radius", 256, 0, 100_000);
                s.from = Pos.read(f, "from", Pos.ORIGIN);
            }
        }
        return new Layer(s);
    }

    private static double required(Fields f, String key, double min, double max) {
        if (!f.has(key)) {
            throw f.bad(key, "this is required");
        }
        return f.number(key, 0, min, max);
    }

    private static void area(Fields f, Builder s, String who, double radius) {
        s.who = f.choice("who", who, WHO);
        s.radius = f.number("radius", radius, 0, MAX_ACTION_RADIUS);
        s.includeSelf = f.flag("include_self", false);
        s.from = Pos.read(f, "from", Pos.ORIGIN);
    }

    private static void visual(String type, Fields f, Builder s) {
        s.kind = Kind.VISUAL;
        Set<String> allowed;
        Spec spec;
        boolean beam = false;
        switch (type) {
            case "preset" -> {
                allowed = with(VISUAL, "preset");
                String name = f.text("preset", null);
                if (name == null || !Catalog.presets().containsKey(name)) {
                    throw f.bad("preset", (name == null ? "a preset layer needs a preset name" : "there is no preset called \"" + name + "\"")
                            + "; the presets are " + Catalog.presets().keySet());
                }
                spec = Catalog.preset(name);
                beam = spec.effect().equals("beam") || BEAM_LIKE.contains(name);
            }
            case "beam", "bolt" -> {
                allowed = with(VISUAL, "path", "style");
                boolean bolt = type.equals("bolt");
                String path = f.choice("path", "straight", Paths.ALL.keySet());
                String style = f.choice("style", bolt ? "lightning" : "plasma", Styles.ALL.keySet());
                spec = Spec.beam(path, style, bolt ? 0x28BFFF : 0x40C0FF).sound("").life(bolt ? 12 : 20).light(4);
                beam = true;
            }
            case "puffs" -> {
                allowed = with(VISUAL, "outer", "rise");
                spec = Spec.of("part_puffs", 0xC8C0B8).sound("").radius(1.5f).life(40)
                        .tune(Tune.NONE.colors(f.color("outer", -1), -1, -1).power((float) f.number("rise", 0.3, 0, 1)));
            }
            case "sparks" -> {
                allowed = with(VISUAL, "gravity");
                spec = Spec.of("part_sparks", 0xFFB030).sound("").radius(2.5f).life(30).light(4)
                        .tune(Tune.NONE.power((float) f.number("gravity", 0.5, 0, 1)));
            }
            case "ring" -> {
                allowed = with(VISUAL, "grow");
                spec = new Spec("part_ring", "", f.flag("grow", true) ? "" : "static", 0, 0x58B8FF, 1, 3, 1, 1, 0, 30, 3, "", Tune.NONE);
            }
            case "orb" -> {
                allowed = with(VISUAL);
                spec = Spec.of("part_orb", 0x9B5CFF).sound("").radius(0.8f).life(40).light(5);
            }
            default -> {
                allowed = with(VISUAL);
                spec = Spec.of("part_light", 0xFFD890).sound("").life(40).light(10);
            }
        }
        f.only(allowed);
        if (f.has("color")) {
            spec = spec.color(f.color("color", 0));
        }
        if (f.has("width")) {
            spec = spec.width((float) f.number("width", 1, 0, 64));
        }
        if (f.has("radius")) {
            spec = spec.radius((float) f.number("radius", 1, 0, 128));
        }
        if (f.has("intensity")) {
            spec = spec.intensity((float) f.number("intensity", 1, 0, 8));
        }
        if (f.has("speed")) {
            spec = spec.speed((float) f.number("speed", 1, 0, 32));
        }
        if (f.has("count")) {
            spec = spec.count(f.whole("count", 0, 0, 256));
        }
        if (f.has("life")) {
            spec = spec.life(f.whole("life", 20, 0, MAX_LIFE));
        }
        if (f.has("light")) {
            spec = spec.light((float) f.number("light", 0, 0, 16));
        }
        if (f.has("sound")) {
            String sound = f.text("sound", "");
            if (!sound.isEmpty() && !Catalog.presets().containsKey(sound)) {
                throw f.bad("sound", "this is the name of the preset whose sound to borrow, or \"\" for silence; for any other sound add a layer with \"type\": \"sound\"");
            }
            spec = spec.sound(sound.isEmpty() ? "" : Catalog.preset(sound).sound());
        }
        Tune tune = spec.tune();
        if (f.has("colors")) {
            Fields colors = new Fields(f.path + ".colors", f.raw("colors"));
            colors.only(Set.of("halo", "body", "core", "second", "arc", "arc_core"));
            tune = tune.colors(colors.color("halo", tune.halo()), colors.color("body", tune.body()), colors.color("core", tune.core()))
                    .second(colors.color("second", tune.second()))
                    .arcs(colors.color("arc", tune.arc()), colors.color("arc_core", tune.arcCore()));
        }
        if (f.has("taper")) {
            tune = tune.spread((float) f.number("taper", 1, 0, 32));
        }
        if (f.has("power")) {
            tune = tune.power((float) f.number("power", 0, 0, 1));
        }
        if (f.has("strength")) {
            tune = tune.strength((float) f.number("strength", 1, 0, 1));
        }
        spec = spec.tune(tune);
        spec = mod(f, spec, "sparks", Spec.SPARKS);
        spec = mod(f, spec, "draw_on", Spec.DRAW_ON);
        spec = mod(f, spec, "flicker", Spec.FLICKER);
        spec = mod(f, spec, "pulse", Spec.PULSE);
        spec = mod(f, spec, "orbs", Spec.ORBS);
        spec = mod(f, spec, "end_glow", Spec.END_GLOW);
        spec = mod(f, spec, "source_glow", Spec.SOURCE_GLOW);
        s.spec = spec;
        s.from = Pos.read(f, "from", beam ? Pos.HAND : Pos.ORIGIN);
        s.to = Pos.read(f, "to", beam ? Pos.ORIGIN : null);
    }

    private static Spec mod(Fields f, Spec spec, String key, int bit) {
        if (!f.has(key)) {
            return spec;
        }
        return f.flag(key, false) ? spec.with(bit) : spec.without(bit);
    }
}
