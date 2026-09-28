package com.danielomari.pixeleditor.commands;

import com.danielomari.pixeleditor.ui.CanvasPanel;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

// Translates raw panel mouse coordinates into image-space coordinates for the tools.
public class TransformMouseEvent {
    public static MouseEvent transform(MouseEvent e, CanvasPanel canvasPanel) {
        // Delegate to the canvas's single source of truth for the screen -> image
        // mapping (zoom + centering offset + bounds clamp), so this conversion is
        // never duplicated.
        Point imagePoint = canvasPanel.screenToImage(e.getX(), e.getY());
        int originalX = imagePoint.x;
        int originalY = imagePoint.y;

        return new MouseEvent(
                e.getComponent(),
                e.getID(),
                e.getWhen(),
                e.getModifiersEx(),
                originalX,
                originalY,
                e.getXOnScreen(),
                e.getYOnScreen(),
                e.getClickCount(),
                e.isPopupTrigger(),
                e.getButton()
        );
    }
}
