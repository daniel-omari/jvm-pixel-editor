package com.danielomari.pixeleditor.util.tools;

import com.danielomari.pixeleditor.commands.Command;
import com.danielomari.pixeleditor.commands.CommandManager;
import com.danielomari.pixeleditor.commands.Drawcommand;
import com.danielomari.pixeleditor.layers.Layer;
import com.danielomari.pixeleditor.ui.CanvasPanel;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.function.Consumer;
import javax.swing.text.JTextComponent;

/**
 * Draws outlined shapes (rectangle, circle, line, triangle, pentagon, hexagon).
 *
 * Drag from one corner to the opposite corner. While dragging:
 *  - Shift (or "Keep proportions") draws regular shapes and snaps lines to 45 degrees
 *  - Alt (or "Draw from centre") grows the shape out from the press point
 *  - a dashed guide box shows the area the cursor controls, plus a live size readout
 *
 * On release the shape stays LIVE (floating, not yet on the layer) with
 * handles: drag inside it to move, drag a square handle to resize, drag the
 * round handle to rotate (Shift snaps to 15 degrees). A line gets a handle on
 * each end instead (drag either end; Shift snaps to 45). Changing the stroke,
 * shape or colour updates it. Enter, clicking away, switching tools or saving
 * places it on its layer; Esc or Delete discards it; the arrow keys nudge it.
 * While it's live, every move / resize / rotate / nudge is its own undo step
 * (the first undo steps back an adjustment, undoing past the start removes
 * the shape); once placed, those steps collapse into a single one.
 *
 * Shapes can be drawn as an outline, filled, or filled with an outline (the
 * outline in the current colour, the inside in a separate fill colour).
 *
 * Geometry comes from ShapeGeometry (the drag) and ShapeFrame (the live
 * shape), shared by the preview and the final drawing, so what you see is
 * exactly what gets placed.
 */
public class ShapeTool implements Tool {
    private static ShapeTool instance;

    private enum Mode { IDLE, DRAWING, MOVING, RESIZING, ROTATING }

    public enum FillStyle {
        OUTLINE("Outline"), FILLED("Filled"), OUTLINE_FILL("Outline + fill");

        private final String label;

        FillStyle(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    // Screen-pixel sizes for the handles (converted to image pixels by zoom).
    private static final double HANDLE_PX = 8;
    private static final double ROTATE_OFFSET_PX = 24;
    private static final double HIT_SLOP_PX = 4;

    private final SelectTool selectTool;
    private CanvasPanel canvas;
    private String currentShape;
    private boolean isDrawing;
    private int strokeWidth = 3;
    private Consumer<Graphics2D> paintListener;
    private MouseAdapter hoverListener;

    // Drawing options (settings panel) and live modifier-key state.
    private FillStyle fillStyle = FillStyle.OUTLINE;
    private Color fillColour = Color.WHITE; // inside colour for "Outline + fill"
    private boolean keepProportions = false;
    private boolean drawFromCenter = false;
    private boolean shiftDown = false;
    private boolean altDown = false;

    // The drag currently in progress.
    private Mode mode = Mode.IDLE;
    private Point startPoint;
    private Point endPoint;

    // The live shape waiting to be placed (null when there isn't one).
    private ShapeFrame pending;
    private boolean flipX, flipY;  // which diagonal a live line runs along
    private Layer pendingLayer;    // the layer it will be placed on
    private ShapeFrame dragStartFrame;
    private int handleSx, handleSy;
    private Point2D fixedLineEnd;  // the end that stays put while dragging the other
    private boolean dragStartFlipX, dragStartFlipY;

    // Shift/Alt tracking (so the preview updates the moment a key changes)
    // plus the live-shape keys: Enter places, Esc/Delete discard, arrows nudge.
    private final KeyEventDispatcher keyWatcher = ev -> {
        int code = ev.getKeyCode();
        if (code == KeyEvent.VK_SHIFT || code == KeyEvent.VK_ALT) {
            shiftDown = ev.isShiftDown();
            altDown = ev.isAltDown();
            if (hasActivity() && canvas != null) canvas.repaint();
            return false; // never consume modifiers
        }
        if (ev.getID() != KeyEvent.KEY_PRESSED || pending == null || mode != Mode.IDLE) return false;
        Component focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (focus instanceof JTextComponent) return false; // typing in a field
        int step = ev.isShiftDown() ? 10 : 1;
        switch (code) {
            case KeyEvent.VK_ENTER: commitPendingShape(); return true;
            case KeyEvent.VK_ESCAPE:
            case KeyEvent.VK_DELETE:
            case KeyEvent.VK_BACK_SPACE: cancelPendingShape(); return true;
            case KeyEvent.VK_LEFT: nudge(-step, 0); return true;
            case KeyEvent.VK_RIGHT: nudge(step, 0); return true;
            case KeyEvent.VK_UP: nudge(0, -step); return true;
            case KeyEvent.VK_DOWN: nudge(0, step); return true;
            default: return false;
        }
    };

    public ShapeTool() {
        this.canvas = CanvasPanel.getInstance();
        this.currentShape = "Rectangle";
        this.selectTool = SelectTool.getInstance();
        // A live shape uses the current colour, so repaint it when that changes.
        ColorTool.addColorChangeListener(() -> {
            if (pending != null && canvas != null) canvas.repaint();
        });
    }

    public static ShapeTool getInstance() {
        if (instance == null) {
            instance = new ShapeTool();
        }
        return instance;
    }

    public static void deactivateShapeTool() {
        if (instance != null) {
            instance.deactivate();
        }
    }

    // ---- live-shape hooks used by saving, undo, New / Open ----

    public static boolean hasPending() {
        return instance != null && instance.pending != null;
    }

    public static void commitPending() {
        if (instance != null) instance.commitPendingShape();
    }

    // Discard the live shape; true if there was one.
    public static boolean cancelPending() {
        return instance != null && instance.cancelPendingShape();
    }

    public void setCanvas(CanvasPanel canvas) {
        if (this.canvas != null) {
            removeCanvasListeners();
        }
        this.canvas = canvas;
        selectTool.setCanvas(canvas);
    }

    // ---- settings (a live shape follows them) ----

    public void setStrokeWidth(int strokeWidth) {
        this.strokeWidth = strokeWidth;
        repaintIfLive();
    }

    public int getStrokeWidth() { return strokeWidth; }
    public String getCurrentShape() { return currentShape; }
    public FillStyle getFillStyle() { return fillStyle; }
    public Color getFillColour() { return fillColour; }

    public void setFillStyle(FillStyle style) {
        fillStyle = style;
        repaintIfLive();
    }

    public void setFillColour(Color colour) {
        if (colour != null) fillColour = colour;
        repaintIfLive();
    }

    public boolean isKeepProportions() { return keepProportions; }
    public void setKeepProportions(boolean keep) { keepProportions = keep; }
    public boolean isDrawFromCenter() { return drawFromCenter; }
    public void setDrawFromCenter(boolean center) { drawFromCenter = center; }

    public void setCurrentShape(String shape) {
        this.currentShape = shape;
        this.isDrawing = true;
        repaintIfLive();
    }

    private void repaintIfLive() {
        if (pending != null && canvas != null) canvas.repaint();
    }

    private boolean hasActivity() {
        return pending != null || mode == Mode.DRAWING;
    }

    // ---- mouse (events arrive already mapped to image coordinates) ----

    @Override
    public void onPress(MouseEvent e) {
        if (!isDrawing) {
            selectTool.onPress(e);
            return;
        }
        if (e.getButton() != MouseEvent.BUTTON1) return;
        readModifiers(e);
        Point p = new Point(e.getX(), e.getY());
        startPoint = p;
        endPoint = new Point(p);

        if (pending != null) {
            dragStartFrame = pending;
            dragStartFlipX = flipX;
            dragStartFlipY = flipY;
            if (isLine()) {
                int end = hitLineEnd(p);
                if (end >= 0) {
                    mode = Mode.RESIZING;
                    fixedLineEnd = lineEnds()[1 - end];
                    return;
                }
            } else if (hitsRotateHandle(p)) {
                mode = Mode.ROTATING;
                return;
            }
            int[] handle = isLine() ? null : hitResizeHandle(p);
            if (handle != null) {
                mode = Mode.RESIZING;
                handleSx = handle[0];
                handleSy = handle[1];
                return;
            }
            if (hitsBody(p)) {
                mode = Mode.MOVING;
                return;
            }
            commitPendingShape(); // clicked away: place it, then start a new shape here
        }
        mode = Mode.DRAWING;
    }

    @Override
    public void onDrag(MouseEvent e) {
        if (!isDrawing) {
            selectTool.onDrag(e);
            return;
        }
        if (mode == Mode.IDLE) return;
        readModifiers(e);
        endPoint = new Point(e.getX(), e.getY());
        switch (mode) {
            case MOVING:
                pending = dragStartFrame.movedBy(endPoint.x - startPoint.x, endPoint.y - startPoint.y);
                break;
            case RESIZING:
                if (isLine()) {
                    setPendingLine(ShapeGeometry.line(fixedLineEnd.getX(), fixedLineEnd.getY(),
                            endPoint.x, endPoint.y, effectiveKeepProportions(), false));
                } else {
                    pending = dragStartFrame.resized(handleSx, handleSy, endPoint.x, endPoint.y,
                            effectiveKeepProportions(), effectiveFromCenter(), 1);
                }
                break;
            case ROTATING:
                pending = dragStartFrame.rotatedFrom(dragStartFrame.angle, startPoint.x, startPoint.y,
                        endPoint.x, endPoint.y, shiftDown);
                break;
            default:
                break;
        }
        canvas.repaint();
    }

    @Override
    public void onRelease(MouseEvent e) {
        if (!isDrawing) {
            selectTool.onRelease(e);
            return;
        }
        if (mode == Mode.DRAWING) {
            readModifiers(e);
            endPoint = new Point(e.getX(), e.getY());
            if (!startPoint.equals(endPoint)) createPending(); // a plain click draws nothing
        } else if (mode != Mode.IDLE && pending != null) {
            recordStep(dragStartFrame, dragStartFlipX, dragStartFlipY);
        }
        mode = Mode.IDLE;
        startPoint = null;
        canvas.repaint();
    }

    private void readModifiers(MouseEvent e) {
        shiftDown = (e.getModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0;
        altDown = (e.getModifiersEx() & InputEvent.ALT_DOWN_MASK) != 0;
    }

    // Settings and modifier keys combine: either one turns the option on.
    private boolean effectiveKeepProportions() { return keepProportions || shiftDown; }
    private boolean effectiveFromCenter() { return drawFromCenter || altDown; }

    private boolean isLine() {
        return "Line".equals(currentShape);
    }

    // ---- the drag that creates a shape ----

    private Rectangle2D dragBox() {
        return ShapeGeometry.dragBox(currentShape, startPoint.x, startPoint.y,
                endPoint.x, endPoint.y, effectiveKeepProportions(), effectiveFromCenter());
    }

    private Line2D dragLine() {
        return ShapeGeometry.line(startPoint.x, startPoint.y, endPoint.x, endPoint.y,
                effectiveKeepProportions(), effectiveFromCenter());
    }

    // Turn the finished drag into a live shape on the active layer.
    private void createPending() {
        if (isLine()) {
            setPendingLine(dragLine());
        } else {
            pending = ShapeFrame.fromBox(dragBox());
            flipX = false;
            flipY = false;
        }
        pendingLayer = canvas.getActiveLayer();
        recordStep(null, false, false); // undoing this step removes the shape
    }

    // A live line is stored as an unrotated frame spanning its two ends.
    private void setPendingLine(Line2D l) {
        pending = ShapeFrame.fromBox(l.getBounds2D());
        flipX = l.getX1() > l.getX2();
        flipY = l.getY1() > l.getY2();
    }

    // Both ends of the live line, in image coordinates.
    private Point2D[] lineEnds() {
        double x1 = flipX ? pending.w / 2 : -pending.w / 2;
        double y1 = flipY ? pending.h / 2 : -pending.h / 2;
        return new Point2D[]{pending.toWorld(x1, y1), pending.toWorld(-x1, -y1)};
    }

    private Shape pendingOutline() {
        return pending.outline(currentShape, flipX, flipY);
    }

    // ---- placing / discarding the live shape ----

    private void commitPendingShape() {
        // The live steps are replaced by the single "place shape" step below.
        CommandManager.getInstance().dropTrailing(c -> c instanceof LiveStep);
        if (pending == null) return;
        Layer target = (pendingLayer != null) ? pendingLayer : canvas.getActiveLayer();
        Drawcommand command = new Drawcommand(canvas, target);
        Graphics2D g = target.getImage().createGraphics();
        prepareGraphics(g);
        paintShape(g, pendingOutline());
        g.dispose();
        pending = null;
        pendingLayer = null;
        command.storeAfterState();
        CommandManager.getInstance().executeCommand(command);
        canvas.repaint();
    }

    private boolean cancelPendingShape() {
        CommandManager.getInstance().dropTrailing(c -> c instanceof LiveStep);
        if (pending == null) return false;
        pending = null;
        pendingLayer = null;
        mode = Mode.IDLE;
        if (canvas != null) canvas.repaint();
        return true;
    }

    private void nudge(int dx, int dy) {
        ShapeFrame before = pending;
        pending = pending.movedBy(dx, dy);
        recordStep(before, flipX, flipY);
        canvas.repaint();
    }

    // ---- live-shape undo steps ----

    // One adjustment of the live shape (before -> current). A null "before"
    // is the step that created it, so undoing that step removes the shape.
    private void recordStep(ShapeFrame before, boolean beforeFlipX, boolean beforeFlipY) {
        if (before != null && sameFrame(before, pending)
                && beforeFlipX == flipX && beforeFlipY == flipY) {
            return; // a click that didn't change anything
        }
        CommandManager.getInstance().executeCommand(
                new LiveStep(before, beforeFlipX, beforeFlipY, pending, flipX, flipY, pendingLayer));
    }

    private static boolean sameFrame(ShapeFrame a, ShapeFrame b) {
        return a.cx == b.cx && a.cy == b.cy && a.w == b.w && a.h == b.h && a.angle == b.angle;
    }

    private void restore(ShapeFrame frame, boolean fx, boolean fy, Layer layer) {
        pending = frame;
        flipX = fx;
        flipY = fy;
        pendingLayer = layer;
        mode = Mode.IDLE;
        if (canvas != null) canvas.repaint();
    }

    // Undo step for the live shape. Only ever sits on top of the history while
    // the shape is live; placing or discarding the shape removes these steps.
    private final class LiveStep implements Command {
        private final ShapeFrame before, after;
        private final boolean beforeFlipX, beforeFlipY, afterFlipX, afterFlipY;
        private final Layer layer;

        LiveStep(ShapeFrame before, boolean bfx, boolean bfy, ShapeFrame after, boolean afx, boolean afy, Layer layer) {
            this.before = before;
            this.after = after;
            this.beforeFlipX = bfx;
            this.beforeFlipY = bfy;
            this.afterFlipX = afx;
            this.afterFlipY = afy;
            this.layer = layer;
        }

        @Override public void execute() { }
        @Override public void undo() { restore(before, beforeFlipX, beforeFlipY, layer); }
        @Override public void redo() { restore(after, afterFlipX, afterFlipY, layer); }
    }

    // Anti-aliasing, literal stroke geometry (STROKE_PURE) and a half-pixel
    // translate, identical for preview and placement so the result is WYSIWYG.
    private void prepareGraphics(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.translate(0.5, 0.5);
        g.setColor(ColorTool.getColor());
        g.setStroke(new BasicStroke(strokeWidth));
    }

    // Draw a shape in the chosen fill style. "Filled" also gets a 1 px edge in
    // the same colour so it covers exactly the pixels it was dragged across.
    // Lines are always just a stroke.
    private void paintShape(Graphics2D g, Shape shape) {
        Color colour = ColorTool.getColor();
        if (!isLine() && fillStyle == FillStyle.FILLED) {
            g.setColor(colour);
            g.fill(shape);
            g.setStroke(new BasicStroke(1f));
            g.draw(shape);
            return;
        }
        if (!isLine() && fillStyle == FillStyle.OUTLINE_FILL) {
            g.setColor(fillColour);
            g.fill(shape);
        }
        g.setColor(colour);
        g.setStroke(new BasicStroke(strokeWidth));
        g.draw(shape);
    }

    // ---- handle hit-testing (handle sizes stay constant on screen) ----

    private double imagePx(double screenPx) {
        return screenPx / canvas.getZoom();
    }

    private Point2D rotateHandle() {
        return pending.toWorld(0, -pending.h / 2 - imagePx(ROTATE_OFFSET_PX));
    }

    private boolean hitsRotateHandle(Point p) {
        return rotateHandle().distance(p.x, p.y) <= imagePx(HANDLE_PX / 2 + HIT_SLOP_PX);
    }

    // {sx, sy} of the resize handle under p, or null.
    private int[] hitResizeHandle(Point p) {
        Point2D local = pending.toLocal(p.x, p.y);
        double r = imagePx(HANDLE_PX / 2 + HIT_SLOP_PX);
        for (int sy = -1; sy <= 1; sy++) {
            for (int sx = -1; sx <= 1; sx++) {
                if (sx == 0 && sy == 0) continue;
                if (Math.abs(local.getX() - sx * pending.w / 2) <= r
                        && Math.abs(local.getY() - sy * pending.h / 2) <= r) {
                    return new int[]{sx, sy};
                }
            }
        }
        return null;
    }

    // Index (0 or 1) of the line end under p, or -1.
    private int hitLineEnd(Point p) {
        Point2D[] ends = lineEnds();
        double r = imagePx(HANDLE_PX / 2 + HIT_SLOP_PX);
        for (int i = 0; i < 2; i++) {
            if (ends[i].distance(p.x, p.y) <= r) return i;
        }
        return -1;
    }

    private boolean hitsBody(Point p) {
        double slop = imagePx(HIT_SLOP_PX) + strokeWidth / 2.0;
        if (isLine()) {
            Point2D[] ends = lineEnds();
            return Line2D.ptSegDist(ends[0].getX(), ends[0].getY(), ends[1].getX(), ends[1].getY(), p.x, p.y) <= slop;
        }
        Point2D local = pending.toLocal(p.x, p.y);
        return Math.abs(local.getX()) <= pending.w / 2 + slop
                && Math.abs(local.getY()) <= pending.h / 2 + slop;
    }

    // Resize cursor that matches the handle's on-screen direction (the shape
    // may be rotated); rotate handle = hand, inside = move.
    private Cursor cursorAt(Point p) {
        if (pending == null) return Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR);
        if (isLine()) {
            if (hitLineEnd(p) >= 0) return Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
            return Cursor.getPredefinedCursor(hitsBody(p) ? Cursor.MOVE_CURSOR : Cursor.CROSSHAIR_CURSOR);
        }
        if (hitsRotateHandle(p)) return Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
        int[] h = hitResizeHandle(p);
        if (h != null) {
            Point2D hp = pending.toWorld(h[0] * pending.w / 2, h[1] * pending.h / 2);
            double deg = Math.toDegrees(Math.atan2(hp.getY() - pending.cy, hp.getX() - pending.cx));
            int octant = (int) Math.floorMod(Math.round(deg / 45), 8);
            int[] cursors = {Cursor.E_RESIZE_CURSOR, Cursor.SE_RESIZE_CURSOR, Cursor.S_RESIZE_CURSOR,
                    Cursor.SW_RESIZE_CURSOR, Cursor.W_RESIZE_CURSOR, Cursor.NW_RESIZE_CURSOR,
                    Cursor.N_RESIZE_CURSOR, Cursor.NE_RESIZE_CURSOR};
            return Cursor.getPredefinedCursor(cursors[octant]);
        }
        if (hitsBody(p)) return Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR);
        return Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR);
    }

    // ---- rendering ----

    private void setupListeners() {
        if (paintListener == null) {
            paintListener = g -> {
                if (!isDrawing) return;
                Graphics2D g2d = (Graphics2D) g.create();
                if (mode == Mode.DRAWING && startPoint != null && endPoint != null) {
                    drawDragPreview(g2d);
                } else if (pending != null) {
                    drawPending(g2d);
                }
                g2d.dispose();
            };
        }
        if (hoverListener == null) {
            hoverListener = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    if (canvas != null && pending != null) {
                        canvas.setCursor(cursorAt(canvas.screenToImage(e.getX(), e.getY())));
                    }
                }
            };
        }
        canvas.addPaintListener(paintListener);
        canvas.removeMouseMotionListener(hoverListener); // never stack duplicates
        canvas.addMouseMotionListener(hoverListener);
    }

    private void removeCanvasListeners() {
        if (canvas == null) return;
        if (paintListener != null) canvas.removePaintListener(paintListener);
        if (hoverListener != null) canvas.removeMouseMotionListener(hoverListener);
    }

    // The shared Graphics is already translated to the document origin and
    // zoomed, so everything here is in image coordinates.
    private void drawDragPreview(Graphics2D g) {
        double zoom = canvas.getZoom();
        prepareGraphics(g);
        boolean isLine = "Line".equals(currentShape);
        Rectangle2D box = dragBox();
        Line2D line = dragLine();
        paintShape(g, ShapeGeometry.outline(currentShape, box, line));

        Graphics2D guide = guideGraphics(g, zoom);
        // Dashed box: shows what the cursor controls for non-rectangular shapes.
        if (!isLine && !"Rectangle".equals(currentShape)) {
            guide.draw(box);
        }
        // Centre marker when growing from the press point.
        if (effectiveFromCenter()) {
            double m = 4 / zoom;
            guide.setStroke(new BasicStroke((float) (1 / zoom)));
            guide.draw(new Line2D.Double(startPoint.x - m, startPoint.y, startPoint.x + m, startPoint.y));
            guide.draw(new Line2D.Double(startPoint.x, startPoint.y - m, startPoint.x, startPoint.y + m));
        }
        guide.dispose();

        String text;
        if (isLine) {
            double dx = line.getX2() - line.getX1();
            double dy = line.getY2() - line.getY1();
            long angle = Math.round(Math.toDegrees(Math.atan2(-dy, dx)));
            if (angle < 0) angle += 360;
            text = Math.round(Math.hypot(dx, dy)) + " px, " + angle + "\u00B0";
        } else {
            text = sizeText(box.getWidth(), box.getHeight());
        }
        drawLabel(g, zoom, endPoint, text);
    }

    // Live shape: outline, dashed frame, square resize handles, round rotate
    // handle. A line just gets a handle on each end.
    private void drawPending(Graphics2D g) {
        double zoom = canvas.getZoom();
        prepareGraphics(g);
        paintShape(g, pendingOutline());

        Graphics2D guide = guideGraphics(g, zoom);
        double hs = HANDLE_PX / zoom;
        if (isLine()) {
            guide.setStroke(new BasicStroke((float) (1 / zoom)));
            for (Point2D end : lineEnds()) drawHandle(guide, end, hs, false);
            guide.dispose();
            if (mode == Mode.RESIZING) {
                Point2D[] ends = lineEnds();
                double dx = ends[1].getX() - ends[0].getX();
                double dy = ends[1].getY() - ends[0].getY();
                long angle = Math.round(Math.toDegrees(Math.atan2(-dy, dx)));
                if (angle < 0) angle += 360;
                drawLabel(g, zoom, endPoint, Math.round(Math.hypot(dx, dy)) + " px, " + angle + "\u00B0");
            }
            return;
        }
        Graphics2D frame = (Graphics2D) guide.create();
        frame.transform(pending.transform());
        frame.draw(new Rectangle2D.Double(-pending.w / 2, -pending.h / 2, pending.w, pending.h));
        frame.dispose();

        Point2D topMid = pending.toWorld(0, -pending.h / 2);
        Point2D rot = rotateHandle();
        guide.setStroke(new BasicStroke((float) (1 / zoom)));
        guide.draw(new Line2D.Double(topMid, rot));

        for (int sy = -1; sy <= 1; sy++) {
            for (int sx = -1; sx <= 1; sx++) {
                if (sx == 0 && sy == 0) continue;
                drawHandle(guide, pending.toWorld(sx * pending.w / 2, sy * pending.h / 2), hs, false);
            }
        }
        drawHandle(guide, rot, hs, true);
        guide.dispose();

        // Readout while adjusting: size when resizing, angle when rotating.
        if (mode == Mode.RESIZING) {
            drawLabel(g, zoom, endPoint, sizeText(pending.w, pending.h));
        } else if (mode == Mode.ROTATING) {
            drawLabel(g, zoom, endPoint, pending.degrees() + "\u00B0");
        }
    }

    // White handle with a dark outline: a square, or a circle for rotation.
    private static void drawHandle(Graphics2D g, Point2D at, double size, boolean round) {
        double x = at.getX() - size / 2, y = at.getY() - size / 2;
        Shape shape = round ? new Ellipse2D.Double(x, y, size, size) : new Rectangle2D.Double(x, y, size, size);
        g.setColor(Color.WHITE);
        g.fill(shape);
        g.setColor(new Color(60, 60, 60));
        g.draw(shape);
    }

    // Thin grey dashed stroke, one screen pixel wide whatever the zoom.
    private static Graphics2D guideGraphics(Graphics2D g, double zoom) {
        Graphics2D guide = (Graphics2D) g.create();
        guide.setColor(new Color(90, 90, 90, 170));
        guide.setStroke(new BasicStroke((float) (1 / zoom), BasicStroke.CAP_BUTT,
                BasicStroke.JOIN_MITER, 10f, new float[]{(float) (4 / zoom)}, 0f));
        return guide;
    }

    // Pixels spanned, inclusive: a drag from pixel 10 to 19 is 10 px.
    private static String sizeText(double w, double h) {
        return (Math.round(w) + 1) + " \u00D7 " + (Math.round(h) + 1) + " px";
    }

    // Small dark label next to the cursor, drawn at a fixed screen size.
    private static void drawLabel(Graphics2D g, double zoom, Point at, String text) {
        if (at == null) return;
        Graphics2D t = (Graphics2D) g.create();
        t.translate(at.x, at.y);
        t.scale(1 / zoom, 1 / zoom);
        t.setStroke(new BasicStroke(1f));
        t.setFont(t.getFont().deriveFont(11f));
        FontMetrics fm = t.getFontMetrics();
        int x = 14, y = 18;
        int w = fm.stringWidth(text) + 10, h = fm.getHeight() + 4;
        t.setColor(new Color(30, 30, 30, 200));
        t.fillRoundRect(x, y, w, h, 6, 6);
        t.setColor(Color.WHITE);
        t.drawString(text, x + 5, y + 2 + fm.getAscent());
        t.dispose();
    }

    // ---- lifecycle ----

    public void activate() {
        deactivate(); // never stack duplicate listeners
        isDrawing = true;
        setupListeners();
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keyWatcher);
        canvas.setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
    }

    // Leaving the tool places any live shape first.
    public void deactivate() {
        commitPendingShape();
        isDrawing = false;
        mode = Mode.IDLE;
        removeCanvasListeners();
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keyWatcher);
        startPoint = null;
        endPoint = null;
        shiftDown = false;
        altDown = false;
        if (canvas != null) {
            canvas.setCursor(Cursor.getDefaultCursor());
        }
    }
}
