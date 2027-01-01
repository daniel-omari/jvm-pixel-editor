package com.danielomari.pixeleditor.util;

import com.danielomari.pixeleditor.commands.CommandManager;
import com.danielomari.pixeleditor.ui.CanvasPanel;
import com.danielomari.pixeleditor.util.tools.InsertTool;
import com.danielomari.pixeleditor.util.tools.SelectTool;
import com.danielomari.pixeleditor.util.tools.ShapeTool;

import java.io.File;

/**
 * One place for the document-level actions shared by the File menu, the
 * top bar and the keyboard shortcuts, so they all behave the same way
 * (including asking about unsaved changes).
 */
public final class FileActions {

    private FileActions() {
    }

    public static void newDocument() {
        if (!SafeExit.confirmDiscardOrSave("Save your changes before starting a new file?")) return;
        SelectTool.getInstance().clearSelection();
        ShapeTool.cancelPending();
        CanvasPanel.getInstance().clearCanvas();
        Save.getResetSave();
        Project.forget();
        CommandManager.getInstance().resetHistory();
    }

    public static void openProject() {
        if (!SafeExit.confirmDiscardOrSave("Save your changes before opening another project?")) return;
        Project.openProject();
    }

    // Inserts onto the current document (it doesn't replace it).
    public static void insertImage() {
        new InsertTool().insert();
    }

    // Ctrl+S: save the project if one is open. A new document is saved as an
    // image, or as a project once it has layers that an image would flatten.
    // Asks where on the first save. Returns false if cancelled or failed.
    public static boolean save() {
        if (Project.getLastProjectFile() != null || !Save.imageHoldsEverything()) {
            return Project.saveProjectQuietly();
        }
        return Save.saveImage();
    }

    // Name shown in the window title.
    public static String documentName() {
        File f = Project.getLastProjectFile();
        if (f == null) f = Save.getLastSavedFile();
        return (f != null) ? f.getName() : "Untitled";
    }
}
