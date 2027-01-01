package com.danielomari.pixeleditor.util;

import com.danielomari.pixeleditor.commands.CommandManager;
import com.danielomari.pixeleditor.util.tools.SelectTool;
import com.danielomari.pixeleditor.util.tools.ShapeTool;

import javax.swing.Timer;

// Periodically re-saves the document while auto-save is on. Uses a Swing
// timer, so saves run on the UI thread and never read the layers while a tool
// is drawing on them. Only saves when there are unsaved changes and the
// document already has a file to save to (it never pops up a dialog).
public class AutomaticSave {
    private static final int INTERVAL_MS = 5 * 60 * 1000; // every 5 minutes
    private final Timer timer;

    public AutomaticSave() {
        timer = new Timer(INTERVAL_MS, e -> autoSave());
        timer.start();
    }

    public void stopAutoSave() {
        timer.stop();
    }

    private void autoSave() {
        if (!CommandManager.getInstance().isDirty()) return;
        // Leave a selection that's being moved alone; try again next time.
        if (SelectTool.getInstance().getselectedContent() != null) return;
        if (ShapeTool.hasPending()) return; // or a shape that's still being adjusted
        if (Project.getLastProjectFile() != null
                || (Save.getLastSavedFile() != null && Save.imageHoldsEverything())) {
            FileActions.save();
        }
    }
}
