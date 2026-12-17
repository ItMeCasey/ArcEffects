package com.itmecasey.arceffects.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A flash once asked the game for about 100,000 rectangles a frame, which froze it for many seconds. */
class EdgeFlashTest {
    @Test
    void aFlashIsFewRectanglesAtAnyScreenSize() {
        int[][] screens = {{427, 240}, {960, 540}, {1920, 1080}, {3840, 2160}, {1720, 720}, {540, 960}};
        for (int[] screen : screens) {
            for (double peak : new double[] {0.35, 0.6, 1.15}) {
                for (int frame = 0; frame < 20; frame++) {
                    int[] count = new int[1];
                    int w = screen[0], h = screen[1];
                    EdgeFlash.draw(w, h, frame * 0.7, peak, 0x9B5CFF, (x0, y0, x1, y1, argb) -> {
                        assertTrue(x0 >= 0 && y0 >= 0 && x0 < x1 && y0 < y1 && x1 <= w && y1 <= h);
                        count[0]++;
                    });
                    assertTrue(count[0] > 100, "the flash draws at " + w + "x" + h);
                    assertTrue(count[0] < 16_000, count[0] + " rectangles at " + w + "x" + h);
                }
            }
        }
    }

    @Test
    void theMiddleOfTheScreenStaysClear() {
        EdgeFlash.draw(960, 540, 3, 1.15, 0xFFFFFF, (x0, y0, x1, y1, argb) ->
                assertTrue(x1 <= 480 || x0 > 480 || y1 <= 270 || y0 > 270));
    }
}
