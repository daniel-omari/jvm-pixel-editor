package com.danielomari.pixeleditor.commands;

import com.danielomari.pixeleditor.ui.CanvasPanel;

/**
 * Undoable pixel edit made by a drawing tool: the "before" snapshot is taken
 * as soon as the tool starts (on mouse press). See {@link LayerSnapshotCommand}.
 */
public class Drawcommand extends LayerSnapshotCommand {

    public Drawcommand(CanvasPanel canvas) {
        super(canvas);
        captureBefore();
    }
}
