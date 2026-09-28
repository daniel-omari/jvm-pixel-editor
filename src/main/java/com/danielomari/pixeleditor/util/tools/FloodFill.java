package com.danielomari.pixeleditor.util.tools;

import java.awt.image.BufferedImage;

/**
 * Scanline flood fill (4-connected) on a pixel array. Each step fills a whole
 * horizontal run and only queues the start of each matching run above and
 * below, so a large area costs a handful of stack entries per row instead of
 * one queued object per pixel.
 */
final class FloodFill {

    private FloodFill() {
    }

    // Fill the region connected to (x, y) with argb. Returns false when there
    // was nothing to do (out of bounds, or the area already has that colour).
    static boolean fill(BufferedImage img, int x, int y, int argb) {
        int w = img.getWidth();
        int h = img.getHeight();
        if (x < 0 || y < 0 || x >= w || y >= h) return false;

        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
        int target = px[y * w + x];
        if (target == argb) return false;

        int[] stack = new int[64];
        int top = 0;
        stack[top++] = y * w + x;

        while (top > 0) {
            int idx = stack[--top];
            if (px[idx] != target) continue;
            int cy = idx / w;
            int row = cy * w;

            // Extend the run left and right, then fill it.
            int lx = idx - row;
            while (lx > 0 && px[row + lx - 1] == target) lx--;
            int rx = idx - row;
            while (rx < w - 1 && px[row + rx + 1] == target) rx++;
            for (int i = lx; i <= rx; i++) px[row + i] = argb;

            // Queue the first pixel of every matching run in the rows above/below.
            for (int ny = cy - 1; ny <= cy + 1; ny += 2) {
                if (ny < 0 || ny >= h) continue;
                int nrow = ny * w;
                boolean inRun = false;
                for (int i = lx; i <= rx; i++) {
                    if (px[nrow + i] == target) {
                        if (!inRun) {
                            if (top == stack.length) stack = java.util.Arrays.copyOf(stack, top * 2);
                            stack[top++] = nrow + i;
                            inRun = true;
                        }
                    } else {
                        inRun = false;
                    }
                }
            }
        }
        img.setRGB(0, 0, w, h, px, 0, w);
        return true;
    }
}
