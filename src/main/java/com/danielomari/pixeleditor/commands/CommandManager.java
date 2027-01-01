package com.danielomari.pixeleditor.commands;

import com.danielomari.pixeleditor.ui.CanvasPanel;
import com.danielomari.pixeleditor.util.tools.SelectTool;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Predicate;

/**
 * Undo/redo history plus "unsaved changes" tracking.
 *
 * History is capped so it can't grow without bound. The document is dirty
 * when the newest command differs from the one that was newest at the last
 * save (so undoing back to the save point makes it clean again), or when a
 * non-undoable change (e.g. renaming a layer) was reported via markDirty().
 */
public class CommandManager {
    private static final int MAX_HISTORY = 100;
    private static CommandManager instance;

    private final Deque<Command> undoStack = new ArrayDeque<>();
    private final Deque<Command> redoStack = new ArrayDeque<>();
    private final List<Runnable> listeners = new ArrayList<>();
    private Command savePoint = null;   // newest command at the last save, null if there was none
    private boolean forcedDirty = false;

    private CommandManager() {
    }

    public static CommandManager getInstance() {
        if (instance == null) {
            instance = new CommandManager();
        }
        return instance;
    }

    // Record an action that has already been applied.
    public void executeCommand(Command command) {
        if (command == null || command.isNoOp()) return;
        undoStack.push(command);
        while (undoStack.size() > MAX_HISTORY) forgetOldest();
        redoStack.clear();
        fireChanged();
    }

    // A null savePoint means the bottom of the history, which moves up when the
    // oldest step goes. If that step came after the save, nothing can lead back
    // to the saved state any more.
    private void forgetOldest() {
        Command oldest = undoStack.removeLast();
        if (savePoint == null) forcedDirty = true;
        else if (savePoint == oldest) savePoint = null;
    }

    public void undo() {
        // A paste / inserted image that hasn't been placed yet isn't in the
        // history; undoing simply removes it.
        if (SelectTool.getInstance().cancelPendingPaste()) {
            fireChanged();
            return;
        }
        if (undoStack.isEmpty()) return;
        Command command = undoStack.pop();
        command.undo();
        afterStep();
        redoStack.push(command);
        fireChanged();
    }

    public void redo() {
        if (redoStack.isEmpty()) return;
        Command command = redoStack.pop();
        command.redo();
        afterStep();
        undoStack.push(command);
        fireChanged();
    }

    // Clear any stale selection and refresh the canvas after undo/redo.
    private void afterStep() {
        SelectTool.getInstance().clearSelection();
        CanvasPanel canvas = CanvasPanel.getInstance();
        if (canvas != null) canvas.repaint();
    }

    // Remove matching steps from the top of the undo history and anywhere in
    // redo. Used when a live shape is placed or discarded: its individual
    // adjustment steps are replaced by one step (or none).
    public void dropTrailing(Predicate<Command> match) {
        boolean changed = false;
        while (!undoStack.isEmpty() && match.test(undoStack.peek())) {
            undoStack.pop();
            changed = true;
        }
        if (redoStack.removeIf(match)) changed = true;
        if (changed) fireChanged();
    }

    public boolean canUndo() {
        return !undoStack.isEmpty() || SelectTool.getInstance().hasPendingPaste();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    // ---- unsaved-changes tracking ----

    public boolean isDirty() {
        return forcedDirty || undoStack.peek() != savePoint;
    }

    // A change that isn't in the undo history (layer rename, visibility, ...).
    public void markDirty() {
        if (!forcedDirty) {
            forcedDirty = true;
            fireChanged();
        }
    }

    public void markSaved() {
        savePoint = undoStack.peek();
        forcedDirty = false;
        fireChanged();
    }

    // Fresh document (New / Open Project): empty history, nothing unsaved.
    public void resetHistory() {
        undoStack.clear();
        redoStack.clear();
        savePoint = null;
        forcedDirty = false;
        fireChanged();
    }

    // Kept for existing callers; same as resetHistory().
    public void clear() {
        resetHistory();
    }

    // Notified after every history / saved-state change (title bar, Undo button).
    public void addChangeListener(Runnable r) {
        listeners.add(r);
    }

    private void fireChanged() {
        for (Runnable r : listeners) r.run();
    }
}
