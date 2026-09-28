package com.danielomari.pixeleditor.util.tools;

import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * The editable frame of a live (not yet placed) shape: a box of size w x h,
 * centred at (cx, cy) and rotated by angle (radians; positive turns clockwise
 * on screen, since y points down). Immutable: every edit returns a new frame.
 *
 * Handles are addressed by signs (sx, sy) in the frame's own axes: (1, 0) is
 * the right edge, (-1, -1) the top-left corner, and so on. Pure geometry, no
 * Swing state, so it is unit-tested headlessly.
 */
final class ShapeFrame {
    final double cx, cy, w, h, angle;

    ShapeFrame(double cx, double cy, double w, double h, double angle) {
        this.cx = cx;
        this.cy = cy;
        this.w = w;
        this.h = h;
        this.angle = angle;
    }

    // Frame for an axis-aligned box (what a fresh drag produces).
    static ShapeFrame fromBox(Rectangle2D b) {
        return new ShapeFrame(b.getCenterX(), b.getCenterY(), b.getWidth(), b.getHeight(), 0);
    }

    // Frame-local -> image coordinates.
    AffineTransform transform() {
        AffineTransform t = new AffineTransform();
        t.translate(cx, cy);
        t.rotate(angle);
        return t;
    }

    Point2D toWorld(double lx, double ly) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        return new Point2D.Double(cx + lx * cos - ly * sin, cy + lx * sin + ly * cos);
    }

    Point2D toLocal(double px, double py) {
        double dx = px - cx, dy = py - cy;
        double cos = Math.cos(angle), sin = Math.sin(angle);
        return new Point2D.Double(dx * cos + dy * sin, -dx * sin + dy * cos);
    }

    // The shape's outline in image coordinates. For a line, flipX/flipY say
    // which diagonal of the frame it runs along.
    Shape outline(String type, boolean flipX, boolean flipY) {
        Rectangle2D box = new Rectangle2D.Double(-w / 2, -h / 2, w, h);
        double x1 = flipX ? w / 2 : -w / 2;
        double y1 = flipY ? h / 2 : -h / 2;
        Line2D line = new Line2D.Double(x1, y1, -x1, -y1);
        return transform().createTransformedShape(ShapeGeometry.outline(type, box, line));
    }

    ShapeFrame movedBy(double dx, double dy) {
        return new ShapeFrame(cx + dx, cy + dy, w, h, angle);
    }

    ShapeFrame withAngle(double a) {
        return new ShapeFrame(cx, cy, w, h, a);
    }

    // Rotate by how far the pointer has swung around the centre since the
    // drag started; snap rounds to 15-degree steps.
    ShapeFrame rotatedFrom(double startAngle, double p0x, double p0y, double px, double py, boolean snap) {
        double a = startAngle + Math.atan2(py - cy, px - cx) - Math.atan2(p0y - cy, p0x - cx);
        if (snap) {
            double step = Math.toRadians(15);
            a = Math.round(a / step) * step;
        }
        return withAngle(a);
    }

    // Resize by dragging handle (sx, sy) to image point (px, py). The opposite
    // side stays fixed in place (or the centre, with fromCenter), in the
    // frame's rotated axes. keepAspect keeps the width:height ratio on corners.
    ShapeFrame resized(int sx, int sy, double px, double py,
                       boolean keepAspect, boolean fromCenter, double minSize) {
        double ux = Math.cos(angle), uy = Math.sin(angle);   // frame's x axis
        double vx = -Math.sin(angle), vy = Math.cos(angle);  // frame's y axis

        double ax, ay; // the fixed point
        if (fromCenter) {
            ax = cx;
            ay = cy;
        } else {
            Point2D a = toWorld(-sx * w / 2, -sy * h / 2);
            ax = a.getX();
            ay = a.getY();
        }
        double du = (px - ax) * ux + (py - ay) * uy;
        double dv = (px - ax) * vx + (py - ay) * vy;
        double reach = fromCenter ? 2 : 1;

        double nw = (sx != 0) ? Math.max(minSize, sx * du * reach) : w;
        double nh = (sy != 0) ? Math.max(minSize, sy * dv * reach) : h;
        if (keepAspect && sx != 0 && sy != 0 && w > 0 && h > 0) {
            double ratio = w / h;
            if (nw / ratio >= nh) nh = nw / ratio; else nw = nh * ratio;
        }

        if (fromCenter) return new ShapeFrame(cx, cy, nw, nh, angle);
        double ou = sx * nw / 2, ov = sy * nh / 2; // new centre, relative to the fixed point
        return new ShapeFrame(ax + ux * ou + vx * ov, ay + uy * ou + vy * ov, nw, nh, angle);
    }

    // Angle in whole degrees, 0-359 (clockwise on screen).
    long degrees() {
        long d = Math.round(Math.toDegrees(angle)) % 360;
        return d < 0 ? d + 360 : d;
    }
}
