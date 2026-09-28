package com.danielomari.pixeleditor.util;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Mirror (symmetry) drawing for the freehand tools. The axes run through the
 * centre of the document: left/right mirrors across the vertical centre line,
 * top/bottom across the horizontal one, four-way across both.
 *
 * Brush and Pencil paint into a stroke buffer, so their strokes are mirrored
 * by reflecting the buffer (pixel-exact, whatever the brush style). The
 * Eraser paints straight onto the layer, so it mirrors its points instead.
 */
public final class Symmetry {

    public enum Mode {
        OFF("Off"), LEFT_RIGHT("Left / right"), TOP_BOTTOM("Top / bottom"), FOUR_WAY("Four-way");

        private final String label;

        Mode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }

        public boolean mirrorsX() {
            return this == LEFT_RIGHT || this == FOUR_WAY;
        }

        public boolean mirrorsY() {
            return this == TOP_BOTTOM || this == FOUR_WAY;
        }
    }

    private static Mode mode = Mode.OFF;
    private static final List<Runnable> listeners = new ArrayList<>();

    private Symmetry() {
    }

    public static Mode getMode() {
        return mode;
    }

    public static void setMode(Mode m) {
        mode = (m != null) ? m : Mode.OFF;
        for (Runnable r : listeners) r.run();
    }

    public static boolean isOn() {
        return mode != Mode.OFF;
    }

    // Notified when the mode changes (e.g. to redraw the axis guides).
    public static void addListener(Runnable r) {
        listeners.add(r);
    }

    // The extra reflections for a mode (the identity is not included). Each
    // maps a w x h document onto itself, so pixel x lands on pixel w - 1 - x.
    static List<AffineTransform> reflections(Mode m, int w, int h) {
        List<AffineTransform> out = new ArrayList<>();
        if (m.mirrorsX()) out.add(new AffineTransform(-1, 0, 0, 1, w, 0));
        if (m.mirrorsY()) out.add(new AffineTransform(1, 0, 0, -1, 0, h));
        if (m == Mode.FOUR_WAY) out.add(new AffineTransform(-1, 0, 0, -1, w, h));
        return out;
    }

    // Draw a stroke buffer plus its reflections (live preview).
    public static void drawMirrored(Graphics2D g, BufferedImage buffer) {
        g.drawImage(buffer, 0, 0, null);
        for (AffineTransform t : reflections(mode, buffer.getWidth(), buffer.getHeight())) {
            g.drawImage(buffer, t, null);
        }
    }

    // A stroke buffer merged with its reflections (the finished stroke).
    public static BufferedImage mirrored(BufferedImage buffer) {
        if (mode == Mode.OFF) return buffer;
        BufferedImage out = new BufferedImage(buffer.getWidth(), buffer.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        drawMirrored(g, buffer);
        g.dispose();
        return out;
    }

    // A point and its reflections in continuous document coordinates, for
    // tools that paint directly (a dab centred on x mirrors to w - x).
    public static List<Point2D> points(double x, double y, int w, int h) {
        return points(mode, x, y, w, h);
    }

    static List<Point2D> points(Mode m, double x, double y, int w, int h) {
        List<Point2D> out = new ArrayList<>();
        out.add(new Point2D.Double(x, y));
        if (m.mirrorsX()) out.add(new Point2D.Double(w - x, y));
        if (m.mirrorsY()) out.add(new Point2D.Double(x, h - y));
        if (m == Mode.FOUR_WAY) out.add(new Point2D.Double(w - x, h - y));
        return out;
    }
}
