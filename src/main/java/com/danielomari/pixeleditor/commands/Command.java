package com.danielomari.pixeleditor.commands;

// A reversible editor action (execute / undo / redo) for the undo-redo stack.
public interface Command {
    void execute();

    void undo();
    void redo();

    // True when the action turned out to change nothing (e.g. a click outside
    // the canvas). The CommandManager skips these so undo never "does nothing".
    default boolean isNoOp() {
        return false;
    }
}
