package com.danielomari.pixeleditor.util.tools;

import com.danielomari.pixeleditor.commands.CommandManager;
import com.danielomari.pixeleditor.commands.Drawcommand;
import com.danielomari.pixeleditor.ui.CanvasPanel;

import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.function.Consumer;

/**
 * Draws outlined shapes (rectangle, circle, line, triangle, pentagon, hexagon).
 *
 * Drag from one corner to the opposite corner. While dragging:
 *  - Shift (or "Keep proportions") draws regular shapes and snaps lines to 45 degrees
 *  - Alt (or "Draw from centre") grows the shape out from the press point
 *  - a dashed guide box shows the area the cursor controls, plus a live size readout
 *
 * All geometry comes from {@link ShapeGeometry}, shared by the preview and the
 * commit, so what you see while dragging is exactly what gets drawn.
 */
public class ShapeTool implements Tool {
    private static ShapeTool instance;
    private final SelectTool selectTool;
    private CanvasPanel canvas;
    private Point startPoint;
    private Point endPoint;
    private String currentShape;
    private boolean isDrawing;
    private int strokeWidth = 3;
    private JPopupMenu shapeMenu;
    private Drawcommand currentCommand;
    private Consumer<Graphics2D> paintListener;

    // Drawing options (settings panel) and live modifier-key state.
    private boolean keepProportions = false;
    private boolean drawFromCenter = false;
    private boolean shiftDown = false;
    private boolean altDown = false;

    // Tracks Shift/Alt so the preview updates the moment a key is pressed,
    // even if the mouse isn't moving.
    private final KeyEventDispatcher modifierWatcher = ev -> {
        int code = ev.getKeyCode();
        if (code == KeyEvent.VK_SHIFT || code == KeyEvent.VK_ALT) {
            shiftDown = ev.isShiftDown();
            altDown = ev.isAltDown();
            if (startPoint != null && canvas != null) canvas.repaint();
        }
        return false; // never consume: other shortcuts keep working
    };

    public ShapeTool() {
        this.canvas = CanvasPanel.getInstance();
        this.currentShape = "Rectangle";
        this.selectTool = SelectTool.getInstance();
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

    public void setCanvas(CanvasPanel canvas) {
        if (this.canvas != null) {
            removeCanvasListeners();
        }
        this.canvas = canvas;
        selectTool.setCanvas(canvas);
    }

    // ---- settings ----
    public void setStrokeWidth(int strokeWidth) { this.strokeWidth = strokeWidth; }
    public int getStrokeWidth() { return strokeWidth; }
    public String getCurrentShape() { return currentShape; }
    public boolean isKeepProportions() { return keepProportions; }
    public void setKeepProportions(boolean keep) { keepProportions = keep; }
    public boolean isDrawFromCenter() { return drawFromCenter; }
    public void setDrawFromCenter(boolean center) { drawFromCenter = center; }

    public void setCurrentShape(String shape) {
        this.currentShape = shape;
        this.isDrawing = true;
    }

    private void setupShapeMenu() {
        shapeMenu = new JPopupMenu();
        String[] shapes = {"Rectangle", "Circle", "Line", "Triangle", "Pentagon", "Hexagon"};
        for (String shape : shapes) {
            JMenuItem shapeButton = new JMenuItem(shape);
            shapeButton.addActionListener(e -> {
                currentShape = shape;
                isDrawing = true;
                shapeMenu.setVisible(false);
            });
            shapeMenu.add(shapeButton);
        }
    }

    public void showShapeMenu(Component invoker) {
        if (shapeMenu == null) {
            setupShapeMenu();
        }
        if (invoker != null) {
            shapeMenu.show(invoker, invoker.getWidth(), 0);
        } else {
            JFrame frame = (JFrame) SwingUtilities.getWindowAncestor(canvas);
            if (frame != null) {
                shapeMenu.show(frame, frame.getWidth() / 2 - 50, frame.getHeight() / 2 - 50);
            }
        }
    }

    // ---- mouse (events arrive already mapped to image coordinates) ----

    @Override
    public void onPress(MouseEvent e) {
        if (isDrawing) {
            readModifiers(e);
            startPoint = new Point(e.getX(), e.getY());
            endPoint = new Point(startPoint);
            currentCommand = new Drawcommand(canvas);
        } else {
            selectTool.onPress(e);
        }
    }

    @Override
    public void onDrag(MouseEvent e) {
        if (isDrawing && startPoint != null) {
            readModifiers(e);
            endPoint = new Point(e.getX(), e.getY());
            canvas.repaint();
        } else {
            selectTool.onDrag(e);
        }
    }

    @Override
    public void onRelease(MouseEvent e) {
        if (isDrawing && startPoint != null) {
            readModifiers(e);
            endPoint = new Point(e.getX(), e.getY());
            drawFinalShape();
        } else {
            selectTool.onRelease(e);
        }
    }

    private void readModifiers(MouseEvent e) {
        shiftDown = (e.getModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0;
        altDown = (e.getModifiersEx() & InputEvent.ALT_DOWN_MASK) != 0;
    }

    // Settings and modifier keys combine: either one turns the option on.
    private boolean effectiveKeepProportions() { return keepProportions || shiftDown; }
    private boolean effectiveFromCenter() { return drawFromCenter || altDown; }

    // ---- geometry (single source for preview and commit) ----

    private Rectangle2D currentBox() {
        return ShapeGeometry.dragBox(currentShape, startPoint.x, startPoint.y,
                endPoint.x, endPoint.y, effectiveKeepProportions(), effectiveFromCenter());
    }

    private Line2D currentLine() {
        return ShapeGeometry.line(startPoint.x, startPoint.y, endPoint.x, endPoint.y,
                effectiveKeepProportions(), effectiveFromCenter());
    }

    private Shape currentOutline() {
        return ShapeGeometry.outline(currentShape, currentBox(), currentLine());
    }

    // Anti-aliasing, literal stroke geometry (STROKE_PURE) and a half-pixel
    // translate, identical for preview and commit so the result is WYSIWYG.
    private void prepareGraphics(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.translate(0.5, 0.5);
        g.setColor(ColorTool.getColor());
        g.setStroke(new BasicStroke(strokeWidth));
    }

    // ---- rendering ----

    private void setupPaintListener() {
        if (paintListener == null) {
            paintListener = g -> {
                if (isDrawing && startPoint != null && endPoint != null) {
                    Graphics2D g2d = (Graphics2D) g.create();
                    drawPreview(g2d);
                    g2d.dispose();
                }
            };
        }
        canvas.addPaintListener(paintListener);
    }

    private void removeCanvasListeners() {
        if (canvas != null && paintListener != null) {
            canvas.removePaintListener(paintListener);
        }
    }

    // The shared Graphics is already translated to the document origin and
    // zoomed, so everything here is in image coordinates.
    private void drawPreview(Graphics2D g) {
        double zoom = canvas.getZoom();
        prepareGraphics(g);
        g.draw(currentOutline());

        // Guides are drawn one screen pixel thick, whatever the zoom.
        Graphics2D guide = (Graphics2D) g.create();
        guide.setColor(new Color(90, 90, 90, 170));
        guide.setStroke(new BasicStroke((float) (1 / zoom), BasicStroke.CAP_BUTT,
                BasicStroke.JOIN_MITER, 10f, new float[]{(float) (4 / zoom)}, 0f));
        boolean isLine = "Line".equals(currentShape);
        // Dashed box: shows what the cursor controls for non-rectangular shapes.
        if (!isLine && !"Rectangle".equals(currentShape)) {
            guide.draw(currentBox());
        }
        // Centre marker when growing from the press point.
        if (effectiveFromCenter()) {
            double m = 4 / zoom;
            guide.setStroke(new BasicStroke((float) (1 / zoom)));
            guide.draw(new Line2D.Double(startPoint.x - m, startPoint.y, startPoint.x + m, startPoint.y));
            guide.draw(new Line2D.Double(startPoint.x, startPoint.y - m, startPoint.x, startPoint.y + m));
        }
        guide.dispose();

        drawSizeReadout(g, zoom, isLine);
    }

    // Small "W x H px" (or length + angle for lines) label next to the cursor,
    // drawn at a fixed screen size.
    private void drawSizeReadout(Graphics2D g, double zoom, boolean isLine) {
        String text;
        if (isLine) {
            Line2D l = currentLine();
            double dx = l.getX2() - l.getX1();
            double dy = l.getY2() - l.getY1();
            long length = Math.round(Math.hypot(dx, dy));
            long angle = Math.round(Math.toDegrees(Math.atan2(-dy, dx)));
            if (angle < 0) angle += 360;
            text = length + " px, " + angle + "°";
        } else {
            Rectangle2D b = currentBox();
            // Pixels spanned, inclusive: a drag from pixel 10 to 19 is 10 px.
            text = (Math.round(b.getWidth()) + 1) + " × " + (Math.round(b.getHeight()) + 1) + " px";
        }

        Graphics2D t = (Graphics2D) g.create();
        t.translate(endPoint.x, endPoint.y);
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

    private void drawFinalShape() {
        if (startPoint == null || endPoint == null) return;

        // A click without a drag draws nothing and leaves no empty undo step.
        if (startPoint.equals(endPoint)) {
            startPoint = null;
            endPoint = null;
            currentCommand = null;
            canvas.repaint();
            return;
        }

        Graphics2D g = CanvasPanel.getInstance().getCanvasImage().createGraphics();
        prepareGraphics(g);
        g.draw(currentOutline());
        g.dispose();

        startPoint = null;
        endPoint = null;
        canvas.repaint();

        if (currentCommand != null) {
            currentCommand.storeAfterState();
            CommandManager.getInstance().executeCommand(currentCommand);
            currentCommand = null;
        }
    }

    // ---- lifecycle ----

    public void activate() {
        deactivate(); // never stack duplicate listeners
        isDrawing = true;
        setupPaintListener();
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(modifierWatcher);
        canvas.setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
    }

    public void deactivate() {
        isDrawing = false;
        removeCanvasListeners();
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(modifierWatcher);
        startPoint = null;
        endPoint = null;
        shiftDown = false;
        altDown = false;
        if (canvas != null) {
            canvas.setCursor(Cursor.getDefaultCursor());
        }
    }
}
