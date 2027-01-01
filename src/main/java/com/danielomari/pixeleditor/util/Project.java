package com.danielomari.pixeleditor.util;

import com.danielomari.pixeleditor.layers.Layer;
import com.danielomari.pixeleditor.layers.LayerStack;
import com.danielomari.pixeleditor.commands.CommandManager;
import com.danielomari.pixeleditor.ui.CanvasPanel;
import com.danielomari.pixeleditor.util.tools.SelectTool;
import com.danielomari.pixeleditor.util.tools.ShapeTool;
import com.danielomari.pixeleditor.util.tools.TextTool;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Native layered project format (.pxe). A .pxe file is just a ZIP archive that
 * stores one PNG per layer plus a small text manifest describing the canvas
 * size, layer order, names, opacity and visibility. Saving and re-opening a
 * .pxe therefore round-trips the full layer stack (unlike a flattened PNG/JPEG
 * export), so work can be put down and picked back up without losing layers.
 */
public final class Project {
    // The largest canvas side, here and in the Canvas Size dialog.
    public static final int MAX_SIDE = 5000;

    private static final String EXT = "pxe";
    private static final String MANIFEST = "manifest.properties";
    private static File lastProjectFile = null;

    private Project() {}

    public static File getLastProjectFile() {
        return lastProjectFile;
    }

    // Forget the project file (New File).
    public static void forget() {
        lastProjectFile = null;
    }

    // ---- Save ----

    // Save to the open project, or ask where if there isn't one yet.
    public static boolean saveProjectQuietly() {
        return (lastProjectFile != null) ? write(lastProjectFile) : saveProject();
    }

    // Always ask for a file (pre-filled with the current project).
    public static boolean saveProject() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save Project");
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Pixel Editor project (*.pxe)", EXT));
        if (lastProjectFile != null) chooser.setSelectedFile(lastProjectFile);

        if (chooser.showSaveDialog(CanvasPanel.getInstance()) != JFileChooser.APPROVE_OPTION) return false;
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith("." + EXT)) {
            file = new File(file.getAbsolutePath() + "." + EXT);
        }
        if (file.exists() && !file.equals(lastProjectFile) && !Save.confirmOverwrite(file)) return false;
        return write(file);
    }

    private static boolean write(File file) {
        CanvasPanel.getInstance().commitFloatingEdits(); // include a live shape / floating selection
        try {
            write(file, CanvasPanel.getInstance().getLayers());
        } catch (IOException ex) {
            showError("Save Project", "Couldn't save the project:\n" + ex.getMessage());
            return false;
        }
        lastProjectFile = file;
        CommandManager.getInstance().markSaved();
        return true;
    }

    // Write to a temporary file first and move it into place, so a failed save
    // can never corrupt an existing project.
    static void write(File file, LayerStack stack) throws IOException {
        List<Layer> layers = stack.layers();
        File temp = new File(file.getAbsolutePath() + ".tmp");
        try {
            try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(temp))) {
                // One PNG per layer (ARGB, so transparency is preserved).
                for (int i = 0; i < layers.size(); i++) {
                    zos.putNextEntry(new ZipEntry("layer_" + i + ".png"));
                    ImageIO.write(layers.get(i).getImage(), "png", zos);
                    zos.closeEntry();
                }
                // Manifest describing the stack.
                Properties m = new Properties();
                m.setProperty("canvas.width", Integer.toString(stack.getWidth()));
                m.setProperty("canvas.height", Integer.toString(stack.getHeight()));
                m.setProperty("active", Integer.toString(stack.getActiveIndex()));
                m.setProperty("layer.count", Integer.toString(layers.size()));
                for (int i = 0; i < layers.size(); i++) {
                    Layer l = layers.get(i);
                    m.setProperty("layer." + i + ".name", l.getName());
                    m.setProperty("layer." + i + ".visible", Boolean.toString(l.getVisible()));
                    m.setProperty("layer." + i + ".opacity", Float.toString(l.getOpacity()));
                    m.setProperty("layer." + i + ".file", "layer_" + i + ".png");
                }
                zos.putNextEntry(new ZipEntry(MANIFEST));
                m.store(zos, "Pixel Editor project");
                zos.closeEntry();
            }
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            temp.delete(); // already gone unless something failed
        }
    }

    // ---- Open ----
    // (FileActions.openProject asks about unsaved changes before calling this.)
    public static void openProject() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Open Project");
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("Pixel Editor project (*.pxe)", EXT));
        if (chooser.showOpenDialog(CanvasPanel.getInstance()) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();

        Document document;
        try {
            document = read(file);
        } catch (IOException ex) {
            showError("Open Project", "Couldn't open \"" + file.getName() + "\":\n" + ex.getMessage());
            return;
        } catch (OutOfMemoryError ex) {
            showError("Open Project", "There isn't enough memory to open \"" + file.getName() + "\".");
            return;
        }

        // Drop everything tied to the previous document: its selection,
        // re-editable text and undo history (undoing into a different
        // document would corrupt it).
        SelectTool.getInstance().clearSelection();
        ShapeTool.cancelPending();
        TextTool.forgetCommittedText();
        CanvasPanel canvas = CanvasPanel.getInstance();
        canvas.getLayers().loadFrom(document.width(), document.height(), document.layers(), document.active());
        lastProjectFile = file;
        Save.getResetSave();
        CommandManager.getInstance().resetHistory();
        canvas.notifyLayersChanged();
        canvas.revalidate();
        canvas.repaint();
    }

    // What a project file holds.
    record Document(int width, int height, List<Layer> layers, int active) {
    }

    // Read a project without touching the open document. Anything wrong with the
    // file is an IOException with a message for the user.
    static Document read(File file) throws IOException {
        try (ZipFile zf = new ZipFile(file)) {
            ZipEntry manifestEntry = zf.getEntry(MANIFEST);
            if (manifestEntry == null) throw new IOException("It isn't a .pxe project (no manifest).");
            Properties m = new Properties();
            try (InputStream in = zf.getInputStream(manifestEntry)) {
                m.load(in);
            }

            int w = Integer.parseInt(m.getProperty("canvas.width", "800"));
            int h = Integer.parseInt(m.getProperty("canvas.height", "600"));
            int count = Integer.parseInt(m.getProperty("layer.count", "0"));
            int active = Integer.parseInt(m.getProperty("active", "0"));
            if (count <= 0) throw new IOException("The project has no layers.");
            if (w <= 0 || h <= 0 || w > MAX_SIDE || h > MAX_SIDE) {
                throw new IOException("A canvas of " + w + " x " + h + " isn't supported.");
            }

            List<Layer> loaded = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                // Every layer is checked, so a damaged project can't open with
                // some missing and then be saved over the original.
                ZipEntry entry = zf.getEntry(m.getProperty("layer." + i + ".file", "layer_" + i + ".png"));
                BufferedImage image = (entry == null) ? null : readImage(zf, entry);
                if (image == null) throw new IOException("Layer " + (i + 1) + " is missing or damaged.");
                loaded.add(new Layer(
                        m.getProperty("layer." + i + ".name", "Layer " + (i + 1)),
                        toArgb(image, w, h),
                        Boolean.parseBoolean(m.getProperty("layer." + i + ".visible", "true")),
                        parseOpacity(m.getProperty("layer." + i + ".opacity", "1.0"))));
            }
            return new Document(w, h, loaded, active);
        } catch (IllegalArgumentException ex) { // bad numbers or escapes in the manifest
            throw new IOException("Its manifest is damaged.", ex);
        }
    }

    // Decode one layer. The size is checked first, because a small file can
    // claim to be an enormous picture.
    private static BufferedImage readImage(ZipFile zf, ZipEntry entry) throws IOException {
        try (InputStream in = zf.getInputStream(entry);
             ImageInputStream stream = ImageIO.createImageInputStream(in)) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream);
                if (reader.getWidth(0) > MAX_SIDE || reader.getHeight(0) > MAX_SIDE) return null;
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    private static void showError(String title, String message) {
        JOptionPane.showMessageDialog(CanvasPanel.getInstance(), message, title, JOptionPane.ERROR_MESSAGE);
    }

    // Normalise any decoded image to an ARGB buffer of the document size so the
    // layer pixels line up with the canvas regardless of how the PNG decoded.
    private static BufferedImage toArgb(BufferedImage src, int w, int h) {
        if (src.getType() == BufferedImage.TYPE_INT_ARGB
                && src.getWidth() == w && src.getHeight() == h) {
            return src;
        }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    private static float parseOpacity(String s) {
        try {
            float opacity = Float.parseFloat(s);
            return Float.isNaN(opacity) ? 1f : Math.max(0f, Math.min(1f, opacity));
        } catch (NumberFormatException e) {
            return 1f;
        }
    }
}
