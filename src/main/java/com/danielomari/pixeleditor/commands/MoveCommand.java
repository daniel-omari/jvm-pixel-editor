package com.danielomari.pixeleditor.commands;

import com.danielomari.pixeleditor.ui.CanvasPanel;

/**
 * Undoable edit made by the selection / rotate flows, where the caller decides
 * when to take the "before" snapshot (storeBeforeState). The originalX /
 * originalY parameters are kept for call-site compatibility.
 */
public class MoveCommand extends LayerSnapshotCommand {

    public MoveCommand(CanvasPanel canvas, int originalX, int originalY) {
        super(canvas);
    }

    public void storeBeforeState() {
        captureBefore();
    }
}
