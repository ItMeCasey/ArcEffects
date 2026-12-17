package com.itmecasey.arceffects.client;

import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** The sound of one effect: played once where it happens, or looped and carried along with it until it ends. */
final class EffectSound extends AbstractTickableSoundInstance {
    private static final Set<String> LOOPS = Set.of("tether", "tractor", "fire", "water", "flamethrower", "dome", "vortex",
            "portal", "web", "trail", "crackle", "outline_arcs", "orbit", "candle", "torch", "campfire", "bonfire", "tornado",
            "smoke_column");

    /** Beams that can be fired or held: a short one plays its shot, a long or endless one plays its loop. */
    private static final Set<String> HELD = Set.of("plasma", "lightning", "laser", "helix", "drain", "glitch", "bezier", "orbs");

    /** The last sound asked for. The server test reads it: a muted client on this version never tells sound listeners. */
    static String last = "";

    private final Supplier<Vec3> where;
    private boolean ending;

    private EffectSound(SoundEvent event, Supplier<Vec3> where, float volume) {
        super(event, SoundSource.AMBIENT, RandomSource.create());
        this.where = where;
        this.looping = true;
        this.delay = 0;
        this.volume = volume;
        move();
    }

    private static SoundEvent event(String name) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("arceffects", name));
    }

    private static float volume(String name) {
        return switch (name) {
            case "lightning_strike" -> 16;
            case "explosion", "water_explosion", "pillar" -> 3;
            case "mushroom", "tornado" -> 5;
            case "candle" -> 0.35f;
            default -> 1;
        };
    }

    /** Starts the named sound at a place. Returns the running loop, or null if it was a one-shot or there is no sound. */
    static EffectSound start(String name, int life, Supplier<Vec3> where) {
        if (HELD.contains(name) && (life <= 0 || life >= 40)) {
            name += "_loop";
        }
        Vec3 at = where.get();
        if (name.isEmpty() || at == null) {
            return null;
        }
        last = name;
        if (LOOPS.contains(name) || name.endsWith("_loop")) {
            EffectSound loop = new EffectSound(event(name), where, volume(name));
            Minecraft.getInstance().getSoundManager().play(loop);
            return loop;
        }
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(event(name).getLocation(), SoundSource.AMBIENT,
                volume(name), 1, RandomSource.create(), false, 0, SoundInstance.Attenuation.LINEAR, at.x, at.y, at.z, false));
        return null;
    }

    static void ui(String name) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event(name), 1.0F));
    }

    void end() {
        ending = true;
    }

    private void move() {
        Vec3 at = where.get();
        if (at != null) {
            x = at.x;
            y = at.y;
            z = at.z;
        }
    }

    @Override
    public void tick() {
        move();
        if (ending) {
            volume -= 0.2f;
            if (volume <= 0) {
                stop();
            }
        }
    }
}
