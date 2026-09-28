package com.danielomari.pixeleditor.util.tools;

import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/**
 * Pure geometry for the Shape tool: turns a drag (anchor + cursor, in image
 * pixels) into the outline to draw. It holds no Swing state, so the live
 * preview and the committed shape share exactly one code path, and it can be
 * unit-tested headlessly.
 *
 * Coordinates are pixel centres (the tool renders with a half-pixel
 * translate), so a drag from pixel A to pixel B produces a shape whose outline
 * passes through both pixels.
 */
final class ShapeGeometry {

    private ShapeGeometry() {
    }

    // Width / height of each shape's regular form, used by "keep proportions".
    static double naturalAspect(String type) {
        switch (type) {
            case "Triangle":
                return 2 / Math.sqrt(3); // equilateral
            case "Pentagon":
                Rectangle2D b = unitPolygon(5, -Math.PI / 2).getBounds2D();
                return b.getWidth() / b.getHeight();
            case "Hexagon":
                return 2 / Math.sqrt(3); // flat top and bottom
            default:
                return 1; // square, circle
        }
    }

    // Bounding box of the drag. Works in any drag direction; keepProportions
    // locks the box to the shape's regular aspect, fromCenter grows it
    // symmetrically around the anchor.
    static Rectangle2D dragBox(String type, int ax, int ay, int cx, int cy,
                               boolean keepProportions, boolean fromCenter) {
        double dx = cx - ax;
        double dy = cy - ay;
        if (keepProportions) {
            double aspect = naturalAspect(type);
            double w = Math.round(Math.max(Math.abs(dx), Math.abs(dy) * aspect));
            double h = Math.round(w / aspect);
            dx = dx < 0 ? -w : w;
            dy = dy < 0 ? -h : h;
        }
        double w = Math.abs(dx);
        double h = Math.abs(dy);
        if (fromCenter) {
            return new Rectangle2D.Double(ax - w, ay - h, 2 * w, 2 * h);
        }
        return new Rectangle2D.Double(Math.min(ax, ax + dx), Math.min(ay, ay + dy), w, h);
    }

    // Line endpoints. keepProportions snaps the angle to multiples of 45
    // degrees; fromCenter mirrors the line through the anchor.
    static Line2D line(int ax, int ay, int cx, int cy,
                       boolean keepProportions, boolean fromCenter) {
        return line((double) ax, (double) ay, (double) cx, (double) cy, keepProportions, fromCenter);
    }

    // Same, for a fractional anchor (the fixed end of a rotated live line).
    static Line2D line(double ax, double ay, double cx, double cy,
                       boolean keepProportions, boolean fromCenter) {
        double dx = cx - ax;
        double dy = cy - ay;
        if (keepProportions && (dx != 0 || dy != 0)) {
            double snapped = Math.round(Math.atan2(dy, dx) / (Math.PI / 4)) * (Math.PI / 4);
            long ux = Math.round(Math.cos(snapped));
            long uy = Math.round(Math.sin(snapped));
            if (ux != 0 && uy != 0) {        // diagonal: equal steps in x and y
                double s = Math.max(Math.abs(dx), Math.abs(dy));
                dx = ux * s;
                dy = uy * s;
            } else if (ux != 0) {            // horizontal
                dx = ux * Math.abs(dx);
                dy = 0;
            } else {                         // vertical
                dx = 0;
                dy = uy * Math.abs(dy);
            }
        }
        if (fromCenter) {
            return new Line2D.Double(ax - dx, ay - dy, ax + dx, ay + dy);
        }
        return new Line2D.Double(ax, ay, ax + dx, ay + dy);
    }

    // The outline to stroke for a given box. Every shape fills its box exactly,
    // so the dragged corner always sits on the shape's bounds.
    static Shape outline(String type, Rectangle2D box, Line2D line) {
        switch (type) {
            case "Circle":
                return new Ellipse2D.Double(box.getX(), box.getY(), box.getWidth(), box.getHeight());
            case "Line":
                return line;
            case "Triangle": {
                Path2D p = new Path2D.Double();
                p.moveTo(box.getCenterX(), box.getY());
                p.lineTo(box.getMaxX(), box.getMaxY());
                p.lineTo(box.getX(), box.getMaxY());
                p.closePath();
                return p;
            }
            case "Pentagon":
                return fitToBox(unitPolygon(5, -Math.PI / 2), box);
            case "Hexagon":
                return fitToBox(unitPolygon(6, 0), box);
            default:
                return new Rectangle2D.Double(box.getX(), box.getY(), box.getWidth(), box.getHeight());
        }
    }

    // Regular polygon on the unit circle, first vertex at startAngle.
    static Path2D unitPolygon(int sides, double startAngle) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < sides; i++) {
            double a = startAngle + i * 2 * Math.PI / sides;
            if (i == 0) {
                p.moveTo(Math.cos(a), Math.sin(a));
            } else {
                p.lineTo(Math.cos(a), Math.sin(a));
            }
        }
        p.closePath();
        return p;
    }

    // Stretch a unit polygon so its own bounds map exactly onto the box.
    // (The old code inscribed polygons in an ellipse, so a pentagon or hexagon
    // never reached the bottom or top of the drag box.)
    static Path2D fitToBox(Path2D unit, Rectangle2D box) {
        Rectangle2D ub = unit.getBounds2D();
        Path2D out = new Path2D.Double();
        double[] c = new double[6];
        boolean first = true;
        for (java.awt.geom.PathIterator it = unit.getPathIterator(null); !it.isDone(); it.next()) {
            int seg = it.currentSegment(c);
            if (seg == java.awt.geom.PathIterator.SEG_CLOSE) {
                out.closePath();
                continue;
            }
            double x = box.getX() + (c[0] - ub.getMinX()) / ub.getWidth() * box.getWidth();
            double y = box.getY() + (c[1] - ub.getMinY()) / ub.getHeight() * box.getHeight();
            if (first) {
                out.moveTo(x, y);
                first = false;
            } else {
                out.lineTo(x, y);
            }
        }
        return out;
    }
}
