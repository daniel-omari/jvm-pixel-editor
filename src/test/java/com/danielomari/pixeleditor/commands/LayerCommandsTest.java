package com.danielomari.pixeleditor.commands;

import com.danielomari.pixeleditor.layers.Layer;
import com.danielomari.pixeleditor.layers.LayerStack;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Adding, moving and renaming layers can be undone.
class LayerCommandsTest {
    private final LayerStack stack = new LayerStack(8, 8);

    private ArrangeLayersCommand arrange(Runnable change) {
        ArrangeLayersCommand command = new ArrangeLayersCommand(stack, change, () -> { });
        command.execute();
        return command;
    }

    private List<String> names() {
        return stack.layers().stream().map(Layer::getName).toList();
    }

    @Test
    void addingALayerCanBeUndoneAndRedoneWithItsPixels() {
        ArrangeLayersCommand add = arrange(stack::addLayer);
        Layer added = stack.active();
        added.getImage().setRGB(1, 1, 0xFF336699);
        add.undo();
        assertEquals(List.of("Background"), names());
        assertEquals(0, stack.getActiveIndex());
        add.redo();
        assertSame(added, stack.active());
        assertEquals(0xFF336699, stack.active().getImage().getRGB(1, 1));
    }

    @Test
    void reorderingCanBeUndone() {
        stack.addLayer("A");
        stack.addLayer("B");
        ArrangeLayersCommand move = arrange(() -> stack.moveLayer(2, 0));
        assertEquals(List.of("B", "Background", "A"), names());
        move.undo();
        assertEquals(List.of("Background", "A", "B"), names());
        assertEquals("B", stack.active().getName());
        move.redo();
        assertEquals(List.of("B", "Background", "A"), names());
    }

    @Test
    void movingTheTopLayerUpIsNotAStep() {
        assertTrue(arrange(stack::moveActiveUp).isNoOp());
    }

    @Test
    void renamingCanBeUndone() {
        Layer layer = stack.active();
        RenameLayerCommand rename = new RenameLayerCommand(layer, "Sky", () -> { });
        rename.execute();
        assertEquals("Sky", layer.getName());
        rename.undo();
        assertEquals("Background", layer.getName());
        rename.redo();
        assertEquals("Sky", layer.getName());
        assertTrue(new RenameLayerCommand(layer, "Sky", () -> { }).isNoOp());
    }
}
