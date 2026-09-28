package com.danielomari.pixeleditor.util.tools;

import com.danielomari.pixeleditor.commands.CommandManager;
import com.danielomari.pixeleditor.ui.CanvasPanel;

import javax.imageio.ImageIO;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

// Imports an external image as a floating selection on the active layer
// (scaled down to fit the document if needed), then hands off to the Select
// tool so it can be moved or resized before it is placed.
public class InsertTool implements Tool {
    private final CanvasPanel canvasPanel;
    private final SelectTool selectTool;

    public InsertTool() {
        canvasPanel = CanvasPanel.getInstance();
        selectTool = SelectTool.getInstance();
    }

    public void insert() {
        Tool previous = canvasPanel.getTool();
        canvasPanel.setTool(this); // commits any selection that was in progress

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Insert Image");
        FileNameExtensionFilter images =
                new FileNameExtensionFilter("Images (PNG, JPEG, BMP, GIF)", "png", "jpg", "jpeg", "bmp", "gif");
        chooser.addChoosableFileFilter(images);
        chooser.setFileFilter(images);

        BufferedImage image = null;
        if (chooser.showOpenDialog(canvasPanel) == JFileChooser.APPROVE_OPTION) {
            image = loadScaled(chooser.getSelectedFile());
        }
        if (image == null) {             // cancelled or unreadable: back to the previous tool
            canvasPanel.setTool(previous);
            return;
        }

        // The image floats (it isn't baked in yet), so moving it never leaves a
        // copy behind; it is stamped onto the layer, as one undo step, when you
        // click away or switch tools.
        SelectTool.updateSelectionAfterInsertion(0, 0, image.getWidth(), image.getHeight(), image);
        SelectTool.resetStartPointAfterInsertion();
        CommandManager.getInstance().markDirty();
        selectTool.setCanvas(canvasPanel);
        canvasPanel.setTool(selectTool);
        selectTool.activate();
        canvasPanel.repaint();
    }

    // Read any supported image as ARGB, scaled down to fit the document.
    // Returns null (after telling the user) if the file isn't a readable image.
    private BufferedImage loadScaled(File file) {
        BufferedImage src;
        try {
            src = ImageIO.read(file);
        } catch (IOException e) {
            src = null;
        }
        if (src == null) {
            JOptionPane.showMessageDialog(canvasPanel,
                    "Couldn't read \"" + file.getName() + "\" as an image.\n"
                            + "Supported formats: PNG, JPEG, BMP and GIF.",
                    "Insert Image", JOptionPane.ERROR_MESSAGE);
            return null;
        }

        int docW = canvasPanel.getCanvasImage().getWidth();
        int docH = canvasPanel.getCanvasImage().getHeight();
        double scale = Math.min(1.0, Math.min((double) docW / src.getWidth(), (double) docH / src.getHeight()));
        int w = Math.max(1, (int) Math.round(src.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(src.getHeight() * scale));

        // Always ARGB: some PNGs decode to a custom image type, which can't be
        // used to create a new BufferedImage directly.
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        if (scale < 1.0) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        }
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    // Placement happens through the Select tool, so the mouse does nothing here.
    @Override public void onPress(MouseEvent e) {}
    @Override public void onDrag(MouseEvent e) {}
    @Override public void onRelease(MouseEvent e) {}
}
