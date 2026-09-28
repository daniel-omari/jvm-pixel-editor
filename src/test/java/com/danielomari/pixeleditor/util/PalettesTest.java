package com.danielomari.pixeleditor.util;

import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Headless tests for palette parsing (Lospec .hex) and the settings round trip. */
class PalettesTest {

    @Test
    void parsesLospecHexAndSkipsJunk() {
        List<Color> c = Palettes.parseHex(Arrays.asList(
                "ff0000", "#00FF00", "", "  0000ff ", "not a colour", "12345", "abcdefg"));
        assertEquals(List.of(Color.RED, Color.GREEN, Color.BLUE), c);
    }

    @Test
    void settingsRoundTrip() {
        List<Color> c = List.of(Color.RED, new Color(0x12, 0x34, 0x56));
        assertEquals(c, Palettes.fromConfig(Palettes.toConfig(c)));
    }

    @Test
    void defaultPaletteHasSixteenColours() {
        assertEquals(16, Palettes.fromConfig(Palettes.DEFAULT).size());
    }
}
