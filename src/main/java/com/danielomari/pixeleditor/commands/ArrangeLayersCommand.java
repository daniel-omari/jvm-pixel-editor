package com.danielomari.pixeleditor.commands;

import com.danielomari.pixeleditor.layers.Layer;
import com.danielomari.pixeleditor.layers.LayerStack;

import java.util.List;

/**
 * Undoable change to which layers there are and their order (add, move up or
 * down, drag and drop). Only the list is remembered, not the pixels. Create it
 * before the change, then call {@link #execute()} to make it.
 */
public class ArrangeLayersCommand implements Command {
    private final LayerStack stack;
    private final Runnable change;
    private final Runnable refresh;
    private final List<Layer> before;
    private final int activeBefore;
    private List<Layer> after;
    private int activeAfter;

    public ArrangeLayersCommand(LayerStack stack, Runnable change, Runnable refresh) {
        this.stack = stack;
        this.change = change;
        this.refresh = refresh;
        this.before = List.copyOf(stack.layers());
        this.activeBefore = stack.getActiveIndex();
    }

    @Override
    public void execute() {
        change.run();
        after = List.copyOf(stack.layers());
        activeAfter = stack.getActiveIndex();
        refresh.run();
    }

    // Moving the top layer up changes nothing, for example.
    @Override
    public boolean isNoOp() {
        return before.equals(after);
    }

    @Override
    public void undo() {
        stack.arrange(before, activeBefore);
        refresh.run();
    }

    @Override
    public void redo() {
        stack.arrange(after, activeAfter);
        refresh.run();
    }
}
