package com.danielomari.pixeleditor.ui.MenuBar;

import com.danielomari.pixeleditor.PixelGraphicEditor;
import com.danielomari.pixeleditor.ui.CanvasPanel;
import com.danielomari.pixeleditor.util.AutomaticSave;
import com.danielomari.pixeleditor.util.Configuration;
import com.danielomari.pixeleditor.util.FileActions;
import com.danielomari.pixeleditor.util.Help;
import com.danielomari.pixeleditor.util.Project;
import com.danielomari.pixeleditor.util.SafeExit;
import com.danielomari.pixeleditor.util.Save;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.formdev.flatlaf.themes.FlatMacLightLaf;

import javax.swing.*;
import java.awt.*;

// Top-bar popups: Home (canvas size, auto-save, theme, grid, layout, help,
// exit) and File (new / open / save for images and projects).
public class HorizontalButtons {
    private static AutomaticSave autoSave = null; // non-null while auto-save is on

    public HorizontalButtons() {
    }

    public void getHomeButton(AbstractButton button) {
        JPopupMenu menu = new JPopupMenu();
        menu.add(item("Canvas Size...", e -> chooseCanvasSize()));
        menu.addSeparator();
        menu.add(toggle("Auto Save", autoSave != null, e -> toggleAutoSave()));
        menu.add(toggle("Dark Theme", isDarkTheme(), e -> toggleTheme()));
        // The grid shows from 800% zoom; the G key toggles it too.
        menu.add(toggle("Pixel Grid", CanvasPanel.getInstance().isGridEnabled(),
                e -> CanvasPanel.getInstance().toggleGrid()));
        menu.addSeparator();
        menu.add(item("Reset Layout", e -> PixelGraphicEditor.resetLayout()));
        menu.add(item("Help", e -> showHelp()));
        menu.addSeparator();
        menu.add(item("Exit", e -> SafeExit.requestExit()));
        menu.show(button, 0, button.getHeight());
    }

    // "Open Image" / "Save Image" work on flattened pictures (PNG/JPEG/BMP);
    // "Open Project" / "Save Project" use the native .pxe format with all layers.
    public void getFileButton(AbstractButton button) {
        JPopupMenu menu = new JPopupMenu();
        menu.add(item("New", e -> FileActions.newDocument()));
        menu.addSeparator();
        menu.add(item("Open Image...", e -> FileActions.insertImage()));
        menu.add(item("Open Project...", e -> FileActions.openProject()));
        menu.addSeparator();
        menu.add(item("Save Image", e -> Save.saveImage()));
        menu.add(item("Save Image As...", e -> Save.saveImageAs()));
        menu.add(item("Save Project...", e -> Project.saveProject()));
        menu.show(button, 0, button.getHeight());
    }

    private static JMenuItem item(String text, java.awt.event.ActionListener action) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(action);
        return item;
    }

    private static JMenuItem toggle(String text, boolean on, java.awt.event.ActionListener action) {
        JCheckBoxMenuItem item = new JCheckBoxMenuItem(text, on);
        item.addActionListener(action);
        return item;
    }

    private void chooseCanvasSize() {
        CanvasPanel canvas = CanvasPanel.getInstance();
        int curW = canvas.getCanvasImage().getWidth();
        int curH = canvas.getCanvasImage().getHeight();

        JComboBox<String> presets = new JComboBox<>(new String[]{
                "Custom", "800 x 600", "1024 x 768", "1280 x 720", "1920 x 1080", "500 x 500"
        });
        JSpinner widthSpin = new JSpinner(new SpinnerNumberModel(curW, 1, 5000, 1));
        JSpinner heightSpin = new JSpinner(new SpinnerNumberModel(curH, 1, 5000, 1));
        presets.addActionListener(e -> {
            String s = (String) presets.getSelectedItem();
            if (s != null && s.contains("x")) {
                String[] parts = s.split("x");
                try {
                    widthSpin.setValue(Integer.parseInt(parts[0].trim()));
                    heightSpin.setValue(Integer.parseInt(parts[1].trim()));
                } catch (NumberFormatException ignored) {
                }
            }
        });

        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        panel.add(new JLabel("Preset:"));
        panel.add(presets);
        panel.add(new JLabel("Width (px):"));
        panel.add(widthSpin);
        panel.add(new JLabel("Height (px):"));
        panel.add(heightSpin);

        int result = JOptionPane.showConfirmDialog(canvas, panel, "Canvas Size",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result == JOptionPane.OK_OPTION) {
            canvas.resizeCanvas((Integer) widthSpin.getValue(), (Integer) heightSpin.getValue());
        }
    }

    private static void toggleAutoSave() {
        if (autoSave == null) {
            autoSave = new AutomaticSave();
        } else {
            autoSave.stopAutoSave();
            autoSave = null;
        }
    }

    // The persisted theme choice; light unless the user switched to dark.
    private static boolean isDarkTheme() {
        return "dark".equals(Configuration.getInstance().getString("ui.theme", "light"));
    }

    // Switch between the FlatLaf dark and light themes at runtime and persist
    // the choice, so the editor reopens the way it was left.
    private static void toggleTheme() {
        boolean toLight = isDarkTheme();
        Configuration config = Configuration.getInstance();
        config.putString("ui.theme", toLight ? "light" : "dark");
        config.save();
        try {
            UIManager.setLookAndFeel(toLight ? new FlatMacLightLaf() : new FlatMacDarkLaf());
            FlatLaf.updateUI();
        } catch (UnsupportedLookAndFeelException ex) {
            // Switching failed; keep the current theme.
        }
    }

    private void showHelp() {
        Frame parentFrame = (Frame) SwingUtilities.getWindowAncestor(PixelGraphicEditor.getCanvas());
        new Help(parentFrame).showHelp();
    }
}
