package com.danielomari.pixeleditor.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Headless tests for mirror drawing: pixel-exact buffer reflection and point mirroring. */
class SymmetryTest {

    private static final int RED = 0xFFFF0000;

    @AfterEach
    void reset() {
        Symmetry.setMode(Symmetry.Mode.OFF);
    }

    private static BufferedImage onePixel() {
        BufferedImage b = new BufferedImage(7, 5, BufferedImage.TYPE_INT_ARGB);
        b.setRGB(1, 1, RED);
        return b;
    }

    private static int count(BufferedImage img) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) if (img.getRGB(x, y) != 0) n++;
        return n;
    }

    @Test
    void fourWayReflectsPixelExactly() {
        Symmetry.setMode(Symmetry.Mode.FOUR_WAY);
        BufferedImage m = Symmetry.mirrored(onePixel());
        assertEquals(RED, m.getRGB(1, 1));
        assertEquals(RED, m.getRGB(5, 1)); // x -> w - 1 - x
        assertEquals(RED, m.getRGB(1, 3)); // y -> h - 1 - y
        assertEquals(RED, m.getRGB(5, 3));
        assertEquals(4, count(m));
    }

    @Test
    void leftRightOnlyMirrorsAcrossTheVerticalAxis() {
        Symmetry.setMode(Symmetry.Mode.LEFT_RIGHT);
        BufferedImage m = Symmetry.mirrored(onePixel());
        assertEquals(RED, m.getRGB(5, 1));
        assertEquals(2, count(m));
    }

    @Test
    void offLeavesTheStrokeAlone() {
        BufferedImage b = onePixel();
        assertSame(b, Symmetry.mirrored(b));
    }

    @Test
    void pointsMirrorInContinuousCoordinates() {
        List<Point2D> pts = Symmetry.points(Symmetry.Mode.FOUR_WAY, 2.0, 1.0, 10, 8);
        assertEquals(4, pts.size());
        assertEquals(8.0, pts.get(1).getX());
        assertEquals(7.0, pts.get(2).getY());
    }
}
