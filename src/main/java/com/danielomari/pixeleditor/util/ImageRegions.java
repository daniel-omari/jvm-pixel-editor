package com.danielomari.pixeleditor.util;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

/**
 * Small pixel-region helpers used by the undo system: find the area where two
 * snapshots differ, and copy / restore just that area. Storing only the
 * changed region (instead of two full-layer copies per stroke) keeps undo
 * history memory proportional to what was actually edited.
 */
public final class ImageRegions {

    private ImageRegions() {
    }

    // Smallest rectangle containing every differing pixel, or null if the two
    // same-sized images are identical.
    public static Rectangle changedBounds(BufferedImage a, BufferedImage b) {
        int w = a.getWidth();
        int h = a.getHeight();
        int[] rowA = new int[w];
        int[] rowB = new int[w];
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            a.getRGB(0, y, w, 1, rowA, 0, w);
            b.getRGB(0, y, w, 1, rowB, 0, w);
            int first = -1;
            for (int x = 0; x < w; x++) {
                if (rowA[x] != rowB[x]) { first = x; break; }
            }
            if (first < 0) continue;
            int last = first;
            for (int x = w - 1; x > first; x--) {
                if (rowA[x] != rowB[x]) { last = x; break; }
            }
            minX = Math.min(minX, first);
            maxX = Math.max(maxX, last);
            minY = Math.min(minY, y);
            maxY = y;
        }
        if (maxX < 0) return null;
        return new Rectangle(minX, minY, maxX - minX + 1, maxY - minY + 1);
    }

    // Independent ARGB copy of a region (or the whole image when r is null).
    public static BufferedImage copy(BufferedImage src, Rectangle r) {
        Rectangle area = (r != null) ? r : new Rectangle(0, 0, src.getWidth(), src.getHeight());
        BufferedImage out = new BufferedImage(area.width, area.height, BufferedImage.TYPE_INT_ARGB);
        int[] row = new int[area.width];
        for (int y = 0; y < area.height; y++) {
            src.getRGB(area.x, area.y + y, area.width, 1, row, 0, area.width);
            out.setRGB(0, y, area.width, 1, row, 0, area.width);
        }
        return out;
    }

    // Write a patch back into dest at (x, y), replacing pixels exactly
    // (including transparency) rather than blending over them.
    public static void restore(BufferedImage dest, BufferedImage patch, int x, int y) {
        Graphics2D g = dest.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.drawImage(patch, x, y, null);
        g.dispose();
    }
}
