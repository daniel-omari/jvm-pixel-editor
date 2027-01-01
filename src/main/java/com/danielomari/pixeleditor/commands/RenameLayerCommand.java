package com.danielomari.pixeleditor.commands;

import com.danielomari.pixeleditor.layers.Layer;

/** Undoable layer rename. */
public class RenameLayerCommand implements Command {
    private final Layer layer;
    private final String before;
    private final String after;
    private final Runnable refresh;

    public RenameLayerCommand(Layer layer, String name, Runnable refresh) {
        this.layer = layer;
        this.before = layer.getName();
        this.after = name;
        this.refresh = refresh;
    }

    @Override
    public boolean isNoOp() {
        return before.equals(after);
    }

    @Override
    public void execute() {
        redo();
    }

    @Override
    public void undo() {
        layer.setName(before);
        refresh.run();
    }

    @Override
    public void redo() {
        layer.setName(after);
        refresh.run();
    }
}
