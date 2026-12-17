package com.itmecasey.arceffects.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CloudFadeTest {
    private static final Clouds.Style FLUFFY = Clouds.PRESETS.get("fluffy"), STORM = Clouds.PRESETS.get("storm"), SWIRL = Clouds.PRESETS.get("swirl");

    private static void run(CloudFade fade, double seconds) {
        for (int i = 0; i < Math.round(seconds * 100); i++) {
            fade.advance(0.01);
        }
    }

    @Test
    void startsWithNothing() {
        CloudFade fade = new CloudFade();
        assertNull(fade.current());
        assertEquals(0, fade.amount());
        assertFalse(fade.fading());
    }

    @Test
    void fadesInFromOff() {
        CloudFade fade = new CloudFade();
        fade.set(STORM);
        assertEquals(STORM, fade.current());
        assertEquals(0, fade.amount());
        run(fade, 1.25);
        assertEquals(0.25, fade.amount(), 0.01);
        run(fade, 2.5);
        assertEquals(0.75, fade.amount(), 0.01);
        run(fade, 2);
        assertEquals(1, fade.amount());
        assertFalse(fade.fading());
    }

    @Test
    void fadesOutAndThenDrawsNothing() {
        CloudFade fade = new CloudFade();
        fade.snap(STORM);
        fade.set(null);
        assertNull(fade.target());
        run(fade, 2.5);
        assertEquals(STORM, fade.current());
        assertEquals(0.5, fade.amount(), 0.01);
        run(fade, 3);
        assertNull(fade.current());
        assertEquals(0, fade.amount());
        assertFalse(fade.fading());
    }

    @Test
    void crossfadesBetweenStyles() {
        CloudFade fade = new CloudFade();
        fade.snap(FLUFFY);
        fade.set(STORM);
        assertEquals(FLUFFY, fade.current());
        run(fade, 2.5);
        Clouds.Style mid = fade.current();
        assertEquals(1, fade.amount());
        assertEquals((FLUFFY.coverage() + STORM.coverage()) / 2, mid.coverage(), 0.01);
        assertEquals((FLUFFY.size() + STORM.size()) / 2, mid.size(), 0.5);
        assertEquals(0.5, mid.flicker(), 0.01);
        int red = mid.color() >> 16 & 255;
        assertTrue(red > 0x59 + 40 && red < 0xFF - 40, "color is between the two");
        run(fade, 3);
        assertEquals(STORM, fade.current());
        assertFalse(fade.fading());
    }

    @Test
    void reversingAFadeInContinuesFromWhereItWas() {
        CloudFade fade = new CloudFade();
        fade.set(STORM);
        run(fade, 2);
        double before = fade.amount();
        fade.set(null);
        assertEquals(before, fade.amount());
        run(fade, 1);
        assertEquals(before - 0.2, fade.amount(), 0.01);
        before = fade.amount();
        fade.set(STORM);
        assertEquals(before, fade.amount());
    }

    @Test
    void reversingACrossfadeContinuesFromTheMixedStyle() {
        CloudFade fade = new CloudFade();
        fade.snap(FLUFFY);
        fade.set(STORM);
        run(fade, 2);
        Clouds.Style mixed = fade.current();
        fade.set(FLUFFY);
        assertEquals(mixed, fade.current());
        fade.advance(0.01);
        assertEquals(mixed.coverage(), fade.current().coverage(), 0.002);
        run(fade, 6);
        assertEquals(FLUFFY, fade.current());
    }

    @Test
    void anotherStyleDuringAFadeOut() {
        CloudFade fade = new CloudFade();
        fade.snap(STORM);
        fade.set(null);
        run(fade, 3);
        double before = fade.amount();
        fade.set(SWIRL);
        assertEquals(STORM, fade.current());
        assertEquals(before, fade.amount());
        run(fade, 6);
        assertEquals(SWIRL, fade.current());
        assertEquals(1, fade.amount());
    }

    @Test
    void askingForTheSameStyleEveryTickDoesNotRestartTheFade() {
        CloudFade fade = new CloudFade();
        fade.snap(FLUFFY);
        fade.set(STORM);
        for (int i = 0; i < 520; i++) {
            fade.set(STORM);
            fade.advance(0.01);
        }
        assertEquals(STORM, fade.current());
    }

    @Test
    void snapIsImmediate() {
        CloudFade fade = new CloudFade();
        fade.snap(STORM);
        assertEquals(STORM, fade.current());
        assertEquals(1, fade.amount());
        assertFalse(fade.fading());
        fade.snap(null);
        assertNull(fade.current());
    }

    @Test
    void onlyComingFromNothingNeedsANewSky() {
        CloudFade fade = new CloudFade();
        fade.set(FLUFFY);
        int made = fade.generation();
        run(fade, 6);
        fade.set(STORM);
        run(fade, 6);
        fade.set(null);
        run(fade, 2);
        fade.set(SWIRL);
        run(fade, 6);
        assertEquals(made, fade.generation());
        fade.set(null);
        run(fade, 6);
        fade.set(FLUFFY);
        assertEquals(made + 1, fade.generation());
    }

    @Test
    void driftChurnAndScaleDoNotJump() {
        CloudFade fade = new CloudFade();
        double ticks = 150000, x = 3000, z = -2000;
        fade.snap(FLUFFY);
        fade.follow(ticks, x, z);
        fade.set(STORM);
        for (int i = 0; i < 600; i++) {
            Clouds.Style was = fade.current();
            double drift = fade.drift(ticks), phase = fade.time(ticks) * was.swirl();
            double u = (x + fade.shiftX() - drift) / was.size(), v = (z + fade.shiftZ()) / was.size();
            fade.advance(0.01);
            fade.follow(ticks, x, z);
            Clouds.Style is = fade.current();
            assertEquals(drift, fade.drift(ticks), 1e-4);
            assertEquals(phase, fade.time(ticks) * is.swirl(), 1e-3);
            assertEquals(u, (x + fade.shiftX() - fade.drift(ticks)) / is.size(), 1e-6);
            assertEquals(v, (z + fade.shiftZ()) / is.size(), 1e-6);
        }
        assertEquals(STORM, fade.current());
    }

    @Test
    void aSteadyStyleIsLaidOutAsItAlwaysWas() {
        CloudFade fade = new CloudFade();
        fade.snap(STORM);
        fade.follow(1234, 10, 20);
        assertEquals(1234 / 20.0 * STORM.speed(), fade.drift(1234));
        assertEquals(1234, fade.time(1234));
        assertEquals(0, fade.shiftX());
        assertEquals(0, fade.shiftZ());
    }
}
