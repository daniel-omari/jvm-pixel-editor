package com.danielomari.pixeleditor.util;

import org.junit.jupiter.api.Test;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Headless tests for the region helpers behind compact undo history. */
class ImageRegionsTest {

    private static BufferedImage blank(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    @Test
    void identicalImagesHaveNoChangedRegion() {
        BufferedImage a = blank(30, 20);
        assertNull(ImageRegions.changedBounds(a, ImageRegions.copy(a, null)));
    }

    @Test
    void changedBoundsIsTheTightBoxAroundEveryDifference() {
        BufferedImage a = blank(50, 40);
        BufferedImage b = ImageRegions.copy(a, null);
        b.setRGB(10, 5, 0xFF00FF00);
        b.setRGB(30, 20, 0xFFFF0000);
        assertEquals(new Rectangle(10, 5, 21, 16), ImageRegions.changedBounds(a, b));
    }

    @Test
    void restorePutsBackExactPixelsIncludingTransparency() {
        BufferedImage original = blank(20, 20);
        original.setRGB(5, 5, 0x80FF0000); // half-transparent red
        BufferedImage edited = ImageRegions.copy(original, null);
        edited.setRGB(5, 5, 0xFF0000FF);
        edited.setRGB(6, 6, 0xFF0000FF);

        Rectangle r = ImageRegions.changedBounds(original, edited);
        BufferedImage patch = ImageRegions.copy(original, r);
        ImageRegions.restore(edited, patch, r.x, r.y);

        assertEquals(0x80FF0000, edited.getRGB(5, 5));
        assertEquals(0, edited.getRGB(6, 6));
    }
}
