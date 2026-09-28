package com.danielomari.pixeleditor.util.tools;

import org.junit.jupiter.api.Test;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Headless tests for the live-shape frame: move, resize and rotate maths. */
class ShapeFrameTest {

    private static final double EPS = 1e-6;
    private final ShapeFrame box = ShapeFrame.fromBox(new Rectangle2D.Double(10, 0, 20, 10));

    @Test
    void draggingAnEdgeKeepsTheOppositeEdgeFixed() {
        ShapeFrame r = box.resized(1, 0, 40, 7, false, false, 1);
        assertEquals(10, r.cx - r.w / 2, EPS);
        assertEquals(30, r.w, EPS);
        assertEquals(10, r.h, EPS);
    }

    @Test
    void keepAspectOnCorners() {
        ShapeFrame r = box.resized(1, 1, 50, 12, true, false, 1);
        assertEquals(2.0, r.w / r.h, EPS);
        assertEquals(10, r.cx - r.w / 2, EPS);
        assertEquals(0, r.cy - r.h / 2, EPS);
    }

    @Test
    void fromCenterKeepsTheCentre() {
        ShapeFrame r = box.resized(1, 0, 35, 5, false, true, 1);
        assertEquals(20, r.cx, EPS);
        assertEquals(30, r.w, EPS);
    }

    // The fixed side must stay put in its rotated axes, not the screen's.
    @Test
    void resizingARotatedShapeKeepsItsOppositeSide() {
        ShapeFrame rot = new ShapeFrame(50, 50, 20, 10, Math.PI / 2);
        Point2D before = rot.toWorld(-rot.w / 2, 0);
        ShapeFrame r = rot.resized(1, 0, 50, 80, false, false, 1);
        Point2D after = r.toWorld(-r.w / 2, 0);
        assertEquals(before.getX(), after.getX(), EPS);
        assertEquals(before.getY(), after.getY(), EPS);
        assertEquals(40, r.w, EPS);
    }

    @Test
    void cannotShrinkPastTheMinimum() {
        assertEquals(1, box.resized(1, 0, 0, 5, false, false, 1).w, EPS);
    }

    @Test
    void rotationFollowsThePointerAndSnaps() {
        ShapeFrame s = new ShapeFrame(0, 0, 10, 10, 0);
        assertEquals(Math.PI / 2, s.rotatedFrom(0, 10, 0, 0, 10, false).angle, EPS);
        double a = Math.toRadians(58);
        assertEquals(60, s.rotatedFrom(0, 10, 0, Math.cos(a) * 10, Math.sin(a) * 10, true).degrees());
        assertEquals(270, new ShapeFrame(0, 0, 1, 1, -Math.PI / 2).degrees());
    }

    @Test
    void localWorldRoundTrip() {
        ShapeFrame rot = new ShapeFrame(50, 50, 20, 10, 0.7);
        Point2D w = rot.toWorld(3, -4);
        Point2D l = rot.toLocal(w.getX(), w.getY());
        assertEquals(3, l.getX(), EPS);
        assertEquals(-4, l.getY(), EPS);
    }

    // An unrotated live shape must match what the drag drew (WYSIWYG).
    @Test
    void unrotatedOutlineMatchesItsBox() {
        Rectangle2D b = new Rectangle2D.Double(12, 7, 33, 21);
        for (String t : new String[]{"Rectangle", "Circle", "Triangle", "Pentagon", "Hexagon"}) {
            Rectangle2D out = ShapeFrame.fromBox(b).outline(t, false, false).getBounds2D();
            assertEquals(b.getX(), out.getX(), EPS, t);
            assertEquals(b.getWidth(), out.getWidth(), EPS, t);
            assertEquals(b.getHeight(), out.getHeight(), EPS, t);
        }
    }
}
