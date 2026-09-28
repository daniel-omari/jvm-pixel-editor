package com.danielomari.pixeleditor.util.tools;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Headless tests for the Shape tool's geometry: drag direction handling,
 * proportional and centre-out boxes, exact box fitting, and line snapping.
 */
class ShapeGeometryTest {

    private static final double EPS = 1e-6;
    private static final Line2D NO_LINE = new Line2D.Double();

    // Compare a box against expected x, y, width, height.
    private static void assertBox(Rectangle2D r, double x, double y, double w, double h) {
        assertEquals(x, r.getX(), EPS, "x");
        assertEquals(y, r.getY(), EPS, "y");
        assertEquals(w, r.getWidth(), EPS, "width");
        assertEquals(h, r.getHeight(), EPS, "height");
    }

    // Vertices of a closed polygon outline.
    private static List<double[]> vertices(Shape s) {
        List<double[]> v = new ArrayList<>();
        double[] c = new double[6];
        for (PathIterator it = s.getPathIterator(null); !it.isDone(); it.next()) {
            if (it.currentSegment(c) != PathIterator.SEG_CLOSE) v.add(new double[]{c[0], c[1]});
        }
        return v;
    }

    @Test
    void dragWorksInEveryDirection() {
        assertBox(ShapeGeometry.dragBox("Circle", 10, 10, 30, 20, false, false), 10, 10, 20, 10);
        assertBox(ShapeGeometry.dragBox("Circle", 30, 20, 10, 10, false, false), 10, 10, 20, 10);
        assertBox(ShapeGeometry.dragBox("Circle", 10, 20, 30, 10, false, false), 10, 10, 20, 10);
    }

    @Test
    void keepProportionsMakesSquareBoxFollowingCursor() {
        assertBox(ShapeGeometry.dragBox("Circle", 0, 0, 20, 5, true, false), 0, 0, 20, 20);
        assertBox(ShapeGeometry.dragBox("Circle", 0, 0, -5, -20, true, false), -20, -20, 20, 20);
    }

    @Test
    void fromCenterGrowsSymmetricallyAroundAnchor() {
        assertBox(ShapeGeometry.dragBox("Circle", 50, 50, 60, 55, false, true), 40, 45, 20, 10);
    }

    // Regression: pentagon/hexagon used to be inscribed in an ellipse and never
    // reached the edges of the drag box.
    @ParameterizedTest
    @ValueSource(strings = {"Rectangle", "Circle", "Triangle", "Pentagon", "Hexagon"})
    void everyShapeFillsItsBoxExactly(String type) {
        Rectangle2D box = new Rectangle2D.Double(10, 20, 37, 23);
        assertBox(ShapeGeometry.outline(type, box, NO_LINE).getBounds2D(), 10, 20, 37, 23);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Triangle", "Pentagon", "Hexagon"})
    void keepProportionsGivesRegularPolygons(String type) {
        Rectangle2D box = ShapeGeometry.dragBox(type, 0, 0, 200, 3, true, false);
        List<double[]> v = vertices(ShapeGeometry.outline(type, box, NO_LINE));
        double first = -1;
        for (int i = 0; i < v.size(); i++) {
            double[] a = v.get(i), b = v.get((i + 1) % v.size());
            double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
            if (first < 0) first = len;
            assertTrue(Math.abs(len - first) / first < 0.03, type + " edges should be equal");
        }
    }

    @Test
    void linesSnapTo45Degrees() {
        Line2D h = ShapeGeometry.line(0, 0, 10, 3, true, false);
        assertEquals(10, h.getX2(), EPS);
        assertEquals(0, h.getY2(), EPS);

        Line2D d = ShapeGeometry.line(0, 0, 10, -9, true, false);
        assertEquals(10, d.getX2(), EPS);
        assertEquals(-10, d.getY2(), EPS);

        Line2D v = ShapeGeometry.line(0, 0, -2, -12, true, false);
        assertEquals(0, v.getX2(), EPS);
        assertEquals(-12, v.getY2(), EPS);
    }

    @Test
    void lineFromCenterMirrorsThroughAnchor() {
        Line2D c = ShapeGeometry.line(5, 5, 8, 9, false, true);
        assertEquals(2, c.getX1(), EPS);
        assertEquals(1, c.getY1(), EPS);
        assertEquals(8, c.getX2(), EPS);
        assertEquals(9, c.getY2(), EPS);
    }

    @Test
    void clickWithoutDragIsSafe() {
        assertDoesNotThrow(() -> {
            Rectangle2D z = ShapeGeometry.dragBox("Hexagon", 4, 4, 4, 4, true, true);
            ShapeGeometry.outline("Hexagon", z, NO_LINE).getBounds2D();
            ShapeGeometry.line(4, 4, 4, 4, true, false);
        });
    }
}
