package com.danielomari.pixeleditor.util.tools;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Headless tests for the scanline flood fill used by the Fill tool. */
class FloodFillTest {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int BLACK = 0xFF000000;
    private static final int RED = 0xFFFF0000;

    private static BufferedImage filled(int w, int h, int argb) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setRGB(x, y, argb);
        return img;
    }

    @Test
    void fillsTheWholeConnectedArea() {
        BufferedImage img = filled(20, 10, WHITE);
        assertTrue(FloodFill.fill(img, 3, 3, RED));
        for (int y = 0; y < 10; y++) for (int x = 0; x < 20; x++) assertEquals(RED, img.getRGB(x, y));
    }

    @Test
    void stopsAtBoundariesAndDoesNotLeakDiagonally() {
        BufferedImage img = filled(9, 9, WHITE);
        // A closed diamond-free box: a vertical wall at x = 4.
        for (int y = 0; y < 9; y++) img.setRGB(4, y, BLACK);
        FloodFill.fill(img, 1, 1, RED);
        assertEquals(RED, img.getRGB(0, 8), "left side filled");
        assertEquals(BLACK, img.getRGB(4, 4), "wall untouched");
        assertEquals(WHITE, img.getRGB(8, 0), "right side untouched");
    }

    @Test
    void followsWindingPaths() {
        // A U-shaped corridor: fill must go down, across and back up.
        BufferedImage img = filled(5, 5, BLACK);
        int[][] path = {{0, 0}, {0, 1}, {0, 2}, {0, 3}, {0, 4}, {1, 4}, {2, 4}, {3, 4}, {4, 4}, {4, 3}, {4, 2}, {4, 1}, {4, 0}};
        for (int[] p : path) img.setRGB(p[0], p[1], WHITE);
        FloodFill.fill(img, 0, 0, RED);
        for (int[] p : path) assertEquals(RED, img.getRGB(p[0], p[1]));
        assertEquals(BLACK, img.getRGB(2, 2));
    }

    @Test
    void noOpCasesReturnFalse() {
        BufferedImage img = filled(4, 4, WHITE);
        assertFalse(FloodFill.fill(img, -1, 0, RED), "outside the image");
        assertFalse(FloodFill.fill(img, 4, 0, RED), "outside the image");
        assertFalse(FloodFill.fill(img, 1, 1, WHITE), "already that colour");
    }
}
