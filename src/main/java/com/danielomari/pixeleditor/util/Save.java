package com.danielomari.pixeleditor.util;

import com.danielomari.pixeleditor.commands.CommandManager;
import com.danielomari.pixeleditor.layers.Layer;
import com.danielomari.pixeleditor.ui.CanvasPanel;

import javax.imageio.ImageIO;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;

// Exports the flattened document to a standard image file (PNG keeps
// transparency; JPEG/BMP are flattened onto white).
public class Save {
    private static File lastSavedFile = null;

    public static File getLastSavedFile() {
        return lastSavedFile;
    }

    // Re-save to the current image file, or ask where on the first save.
    public static boolean saveImage() {
        if (lastSavedFile == null) return saveImageAs();
        return write(lastSavedFile, formatOf(lastSavedFile));
    }

    // Always ask for a file. Cancelling keeps the previous file as the target.
    public static boolean saveImageAs() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save Image As");
        chooser.setAcceptAllFileFilterUsed(false);
        FileFilter png = new FileNameExtensionFilter("PNG image (*.png)", "png");
        FileFilter jpg = new FileNameExtensionFilter("JPEG image (*.jpg)", "jpg", "jpeg");
        FileFilter bmp = new FileNameExtensionFilter("BMP image (*.bmp)", "bmp");
        chooser.addChoosableFileFilter(png);
        chooser.addChoosableFileFilter(jpg);
        chooser.addChoosableFileFilter(bmp);
        chooser.setFileFilter(png);
        if (lastSavedFile != null) chooser.setSelectedFile(lastSavedFile);

        if (chooser.showSaveDialog(CanvasPanel.getInstance()) != JFileChooser.APPROVE_OPTION) return false;

        FileFilter chosen = chooser.getFileFilter();
        String format = (chosen == jpg) ? "jpg" : (chosen == bmp) ? "bmp" : "png";
        File file = withExtension(chooser.getSelectedFile(), format);
        if (file.exists() && !confirmOverwrite(file)) return false;
        return write(file, format);
    }

    // An image file has no layers, so one layer at full opacity is all it can hold.
    public static boolean imageHoldsEverything() {
        List<Layer> layers = CanvasPanel.getInstance().getLayers().layers();
        return layers.size() == 1 && layers.get(0).getVisible() && layers.get(0).getOpacity() == 1f;
    }

    private static boolean write(File file, String format) {
        CanvasPanel.getInstance().commitFloatingEdits(); // include a live shape / floating selection
        BufferedImage image = renderForSave(format);
        try {
            if (!ImageIO.write(image, format, file)) {
                throw new IOException("No " + format.toUpperCase() + " writer available");
            }
        } catch (IOException e) {
            JOptionPane.showMessageDialog(CanvasPanel.getInstance(),
                    "Couldn't save \"" + file.getName() + "\":\n" + e.getMessage(),
                    "Save Image", JOptionPane.ERROR_MESSAGE);
            return false;
        }
        lastSavedFile = file;
        // Exporting a picture doesn't save the project, or layers it can't hold.
        if (Project.getLastProjectFile() == null && imageHoldsEverything()) {
            CommandManager.getInstance().markSaved();
        }
        return true;
    }

    // Flatten the layers for export. PNG keeps transparency; JPEG/BMP have no
    // alpha channel, so those are composited onto a white background.
    private static BufferedImage renderForSave(String format) {
        BufferedImage flat = CanvasPanel.getInstance().getFlattenedImage();
        if ("png".equals(format)) {
            return flat;
        }
        BufferedImage rgb = new BufferedImage(flat.getWidth(), flat.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
        g.drawImage(flat, 0, 0, null);
        g.dispose();
        return rgb;
    }

    private static String formatOf(File f) {
        String n = f.getName().toLowerCase();
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "jpg";
        if (n.endsWith(".bmp")) return "bmp";
        return "png";
    }

    private static File withExtension(File f, String format) {
        String n = f.getName().toLowerCase();
        boolean ok = "jpg".equals(format) ? (n.endsWith(".jpg") || n.endsWith(".jpeg")) : n.endsWith("." + format);
        return ok ? f : new File(f.getAbsolutePath() + "." + format);
    }

    // Shared "file exists" prompt for image and project saves.
    static boolean confirmOverwrite(File file) {
        return JOptionPane.showConfirmDialog(CanvasPanel.getInstance(),
                "\"" + file.getName() + "\" already exists. Replace it?",
                "Confirm Save As", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
                == JOptionPane.YES_OPTION;
    }

    // Forget the target file (New File / Open Project).
    public static void getResetSave() {
        lastSavedFile = null;
    }
}
