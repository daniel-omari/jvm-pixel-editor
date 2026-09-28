package com.danielomari.pixeleditor.util.tools;

import com.danielomari.pixeleditor.commands.CommandManager;
import com.danielomari.pixeleditor.commands.Drawcommand;
import com.danielomari.pixeleditor.ui.CanvasPanel;

import java.awt.Color;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

// Holds the current drawing colour and recent colours, and is the Fill tool:
// clicking the canvas flood-fills the clicked area on the active layer.
public class ColorTool implements Tool {
    private static final int MAX_RECENT = 6; // matches the six swatches in the Colour panel
    private static Color currentColor = Color.BLACK;
    private static final List<Color> recentColors = new ArrayList<>();
    private static final List<Runnable> changeListeners = new ArrayList<>();

    public static Color getColor() {
        return currentColor;
    }

    // Set the colour and recolour an active selection with it.
    public static void setColor(Color color) {
        currentColor = color;
        SelectTool selectTool = SelectTool.getInstance();
        if (selectTool != null) {
            selectTool.recolourSelection(color);
        }
        addRecentColour(color);
        fireColorChanged();
    }

    // Set the current colour WITHOUT recolouring an active selection (eyedropper).
    public static void pickColor(Color color) {
        currentColor = color;
        addRecentColour(color);
        fireColorChanged();
    }

    // Live update while dragging a picker: set the colour + notify, but don't
    // spam the recent-colours list (that happens on commit via pickColor).
    public static void setCurrentColorLive(Color color) {
        currentColor = color;
        fireColorChanged();
    }

    private static void addRecentColour(Color color) {
        recentColors.remove(color);
        recentColors.add(0, color);
        while (recentColors.size() > MAX_RECENT) {
            recentColors.remove(recentColors.size() - 1);
        }
    }

    public static List<Color> getRecentColors() {
        return recentColors;
    }

    // Notify UI (e.g. the Colour panel) when the current colour changes.
    public static void addColorChangeListener(Runnable r) {
        changeListeners.add(r);
    }

    private static void fireColorChanged() {
        for (Runnable r : changeListeners) r.run();
    }

    // Left or right click fills.
    @Override
    public void onPress(MouseEvent e) {
        if (e.getButton() != MouseEvent.BUTTON1 && e.getButton() != MouseEvent.BUTTON3) return;
        CanvasPanel canvas = CanvasPanel.getInstance();
        Drawcommand command = new Drawcommand(canvas);
        if (FloodFill.fill(canvas.getCanvasImage(), e.getX(), e.getY(), currentColor.getRGB())) {
            canvas.repaint();
            command.storeAfterState();
            CommandManager.getInstance().executeCommand(command);
        }
    }

    @Override public void onRelease(MouseEvent e) {}
    @Override public void onDrag(MouseEvent e) {}
}
