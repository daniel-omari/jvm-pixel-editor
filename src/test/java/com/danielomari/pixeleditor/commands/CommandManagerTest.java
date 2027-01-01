package com.danielomari.pixeleditor.commands;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Headless tests for undo/redo history and unsaved-changes tracking. */
class CommandManagerTest {

    private final CommandManager manager = CommandManager.getInstance();
    private final List<String> log = new ArrayList<>();

    // A command that just records what happened to it.
    private Command step(String name) {
        return new Command() {
            @Override public void execute() { }
            @Override public void undo() { log.add("undo " + name); }
            @Override public void redo() { log.add("redo " + name); }
        };
    }

    @BeforeEach
    void freshHistory() {
        manager.resetHistory();
        log.clear();
    }

    @Test
    void undoAndRedoRunInStackOrder() {
        manager.executeCommand(step("a"));
        manager.executeCommand(step("b"));
        manager.undo();
        manager.undo();
        manager.redo();
        assertEquals(List.of("undo b", "undo a", "redo a"), log);
    }

    @Test
    void newCommandClearsRedo() {
        manager.executeCommand(step("a"));
        manager.undo();
        manager.executeCommand(step("b"));
        assertFalse(manager.canRedo());
    }

    @Test
    void noOpCommandsAreNotRecorded() {
        manager.executeCommand(new Command() {
            @Override public void execute() { }
            @Override public void undo() { log.add("should not run"); }
            @Override public void redo() { }
            @Override public boolean isNoOp() { return true; }
        });
        assertFalse(manager.canUndo());
        assertFalse(manager.isDirty());
    }

    @Test
    void historyIsCapped() {
        for (int i = 0; i < 150; i++) manager.executeCommand(step("s" + i));
        int undone = 0;
        while (manager.canUndo()) {
            manager.undo();
            undone++;
        }
        assertEquals(100, undone);
    }

    @Test
    void dirtyTracksTheSavePoint() {
        assertFalse(manager.isDirty(), "fresh document");
        manager.executeCommand(step("a"));
        assertTrue(manager.isDirty());
        manager.markSaved();
        assertFalse(manager.isDirty());
        manager.executeCommand(step("b"));
        assertTrue(manager.isDirty());
        manager.undo();
        assertFalse(manager.isDirty(), "undoing back to the save point is clean again");
    }

    // The saved state can drop off the far end of the capped history.
    @Test
    void undoingEverythingAfterALongSessionIsStillDirty() {
        for (int i = 0; i < 101; i++) manager.executeCommand(step("s" + i));
        while (manager.canUndo()) manager.undo();
        assertTrue(manager.isDirty(), "the first step can't be undone any more");
    }

    @Test
    void theSavePointSurvivesAsLongAsItCanBeReached() {
        manager.executeCommand(step("saved"));
        manager.markSaved();
        for (int i = 0; i < 100; i++) manager.executeCommand(step("s" + i));
        while (manager.canUndo()) manager.undo();
        assertFalse(manager.isDirty(), "100 steps lead exactly back to the save");
        for (int i = 0; i < 101; i++) manager.executeCommand(step("t" + i));
        while (manager.canUndo()) manager.undo();
        assertTrue(manager.isDirty(), "101 don't");
    }

    // Placing a live shape swaps its adjustment steps for one step.
    @Test
    void dropTrailingRemovesMatchingStepsFromTheTopAndFromRedo() {
        Command keep = step("keep");
        manager.executeCommand(keep);
        manager.executeCommand(step("live1"));
        manager.executeCommand(step("live2"));
        manager.undo(); // live2 moves to redo
        manager.dropTrailing(c -> c != keep);
        assertFalse(manager.canRedo());
        manager.undo();
        assertEquals(List.of("undo live2", "undo keep"), log);
        assertFalse(manager.canUndo());
    }

    @Test
    void markDirtyCoversNonUndoableChanges() {
        manager.markDirty();
        assertTrue(manager.isDirty());
        manager.markSaved();
        assertFalse(manager.isDirty());
    }
}
