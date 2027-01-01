package com.danielomari.pixeleditor.util;

import com.danielomari.pixeleditor.layers.Layer;
import com.danielomari.pixeleditor.layers.LayerStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The .pxe format: what goes in comes back out, and damaged files are refused.
class ProjectTest {
    @TempDir
    Path folder;
    private File file;

    @BeforeEach
    void saveAProject() throws IOException {
        LayerStack stack = new LayerStack(40, 30);
        Layer sky = stack.addLayer("Sky \u2601 = #1: \"blue\"");
        sky.getImage().setRGB(3, 4, 0x80123456); // half transparent
        sky.setOpacity(0.35f);
        stack.addLayer("Hidden").setVisible(false);
        stack.setActive(1);
        file = folder.resolve("drawing.pxe").toFile();
        Project.write(file, stack);
    }

    @Test
    void aProjectComesBackExactlyAsItWasSaved() throws IOException {
        Project.Document read = Project.read(file);
        assertEquals(40, read.width());
        assertEquals(30, read.height());
        assertEquals(1, read.active());
        assertEquals(3, read.layers().size());
        assertEquals("Background", read.layers().get(0).getName());
        Layer sky = read.layers().get(1);
        assertEquals("Sky \u2601 = #1: \"blue\"", sky.getName());
        assertEquals(0.35f, sky.getOpacity());
        assertEquals(0x80123456, sky.getImage().getRGB(3, 4));
        assertEquals(0, sky.getImage().getRGB(0, 0));
        assertTrue(sky.getVisible());
        assertFalse(read.layers().get(2).getVisible());
    }

    @Test
    void aFailedSaveLeavesTheOldProjectAlone() throws IOException {
        byte[] before = Files.readAllBytes(file.toPath());
        Files.createDirectory(folder.resolve("drawing.pxe.tmp")); // where the new one would be written
        assertThrows(IOException.class, () -> Project.write(file, new LayerStack(5, 5)));
        assertArrayEquals(before, Files.readAllBytes(file.toPath()));
    }

    @Test
    void anEnormousCanvasIsRefused() throws IOException {
        edit("canvas.width=40", "canvas.width=2000000000");
        assertRefused("isn't supported");
    }

    @Test
    void aMissingLayerIsRefusedInsteadOfSkipped() throws IOException {
        edit("layer_1.png", "nowhere.png");
        assertRefused("Layer 2 is missing");
    }

    @Test
    void aDamagedManifestIsRefused() throws IOException {
        edit("layer.count=3", "layer.count=three");
        assertRefused("manifest is damaged");
    }

    @Test
    void otherFilesAreRefused() throws IOException {
        Files.writeString(file.toPath(), "not a project");
        assertThrows(IOException.class, () -> Project.read(file));
    }

    @Test
    void impossibleOpacityIsClamped() throws IOException {
        edit("layer.1.opacity=0.35", "layer.1.opacity=7");
        assertEquals(1f, Project.read(file).layers().get(1).getOpacity());
    }

    private void assertRefused(String message) {
        IOException error = assertThrows(IOException.class, () -> Project.read(file));
        assertTrue(error.getMessage().contains(message), error.getMessage());
    }

    private void edit(String from, String to) throws IOException {
        try (FileSystem zip = FileSystems.newFileSystem(URI.create("jar:" + file.toURI()), Map.of())) {
            Path manifest = zip.getPath("manifest.properties");
            String text = Files.readString(manifest);
            assertTrue(text.contains(from), text);
            Files.writeString(manifest, text.replace(from, to));
        }
    }
}
