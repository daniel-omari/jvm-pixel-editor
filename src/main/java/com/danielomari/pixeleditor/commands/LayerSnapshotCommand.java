package com.danielomari.pixeleditor.commands;

import com.danielomari.pixeleditor.layers.Layer;
import com.danielomari.pixeleditor.ui.CanvasPanel;
import com.danielomari.pixeleditor.util.ImageRegions;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;

/**
 * Undoable pixel edit on ONE layer (the layer active when the command was
 * created), so undo/redo stay correct whichever layer is active later.
 *
 * A full snapshot is taken before the edit; once the edit is finished only the
 * changed rectangle is kept (before and after), so a small brush stroke on a
 * large canvas costs kilobytes of history instead of two full-layer copies.
 * If the edit changed the image size (e.g. a rotation), whole images are kept.
 */
public abstract class LayerSnapshotCommand implements Command {
    private final CanvasPanel canvas;
    private final Layer layer;
    private BufferedImage before;   // full snapshot, cropped to 'region' once finished
    private BufferedImage after;
    private Rectangle region;       // changed area; null = whole image
    private boolean noChange;

    LayerSnapshotCommand(CanvasPanel canvas) {
        this(canvas, canvas.getActiveLayer());
    }

    LayerSnapshotCommand(CanvasPanel canvas, Layer layer) {
        this.canvas = canvas;
        this.layer = layer;
    }

    void captureBefore() {
        before = ImageRegions.copy(layer.getImage(), null);
    }

    // Record the result of the edit and shrink the history to the changed area.
    public void storeAfterState() {
        BufferedImage now = layer.getImage();
        if (before == null) {                 // nothing to undo back to
            noChange = true;
            return;
        }
        if (before.getWidth() == now.getWidth() && before.getHeight() == now.getHeight()) {
            Rectangle changed = ImageRegions.changedBounds(before, now);
            if (changed == null) {
                noChange = true;
                before = null;
                return;
            }
            region = changed;
            before = ImageRegions.copy(before, changed);
            after = ImageRegions.copy(now, changed);
        } else {
            region = null;
            after = ImageRegions.copy(now, null);
        }
    }

    @Override
    public boolean isNoOp() {
        return noChange;
    }

    @Override
    public void execute() {
        redo();
    }

    @Override
    public void undo() {
        apply(before);
    }

    @Override
    public void redo() {
        apply(after);
    }

    private void apply(BufferedImage state) {
        if (state == null) return;
        if (region == null) {
            layer.setImage(ImageRegions.copy(state, null));
        } else {
            ImageRegions.restore(layer.getImage(), state, region.x, region.y);
        }
        canvas.repaint();
    }
}
