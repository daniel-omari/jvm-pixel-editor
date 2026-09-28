package com.danielomari.pixeleditor.util.tools;

import com.danielomari.pixeleditor.ui.CanvasPanel;

import java.awt.Point;
import java.awt.event.MouseEvent;

// Zoom tool. Left-click zooms in and right-click zooms out around the clicked
// point; dragging left/right scrubs the zoom continuously. It works on the
// canvas's own zoom, so switching to or away from it never changes your view.
public class MagnifierTool implements Tool {
    private static final float STEP = 1.25f;          // per click
    private static final double SCRUB_PER_PX = 1.01;  // per pixel dragged
    private final CanvasPanel canvasPanel;
    private Point anchorScreen;  // zoom stays centred here while scrubbing
    private int lastScreenX;

    public MagnifierTool(CanvasPanel canvasPanel) {
        this.canvasPanel = canvasPanel;
    }

    @Override
    public void onPress(MouseEvent e) {
        // Events arrive in image coordinates; zoom anchors are screen points.
        anchorScreen = canvasPanel.imageToScreen(e.getX(), e.getY());
        lastScreenX = e.getXOnScreen();
        float zoom = canvasPanel.getZoom();
        if (e.getButton() == MouseEvent.BUTTON1) {
            canvasPanel.zoomAtPoint(zoom * STEP, anchorScreen.x, anchorScreen.y);
        } else if (e.getButton() == MouseEvent.BUTTON3) {
            canvasPanel.zoomAtPoint(zoom / STEP, anchorScreen.x, anchorScreen.y);
        }
    }

    @Override
    public void onDrag(MouseEvent e) {
        if (anchorScreen == null) return;
        int dx = e.getXOnScreen() - lastScreenX;
        lastScreenX = e.getXOnScreen();
        if (dx == 0) return;
        float zoom = (float) (canvasPanel.getZoom() * Math.pow(SCRUB_PER_PX, dx));
        canvasPanel.zoomAtPoint(zoom, anchorScreen.x, anchorScreen.y);
    }

    @Override
    public void onRelease(MouseEvent e) {
        anchorScreen = null;
    }

    // Kept for CanvasPanel.setTool; the zoom level belongs to the canvas now.
    public void activate() {
    }

    public void deactivate() {
    }
}
