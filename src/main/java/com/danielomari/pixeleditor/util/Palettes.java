package com.danielomari.pixeleditor.util;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * Colour palettes: the built-in default, Lospec ".hex" files (one RRGGBB
 * colour per line), and the compact string used to remember the palette in
 * the settings file.
 */
public final class Palettes {

    // A general-purpose 16-colour starter palette.
    public static final String DEFAULT =
            "000000,FFFFFF,7F7F7F,C3C3C3,880015,ED1C24,FF7F27,FFF200,"
                    + "22B14C,B5E61D,00A2E8,99D9EA,3F48CC,7092BE,A349A4,C8BFE7";

    private Palettes() {
    }

    // Parse Lospec .hex lines. Tolerates a leading '#', blank lines and
    // comments; anything that isn't a 6-digit hex colour is skipped.
    public static List<Color> parseHex(Iterable<String> lines) {
        List<Color> colours = new ArrayList<>();
        for (String raw : lines) {
            if (raw == null) continue;
            String line = raw.trim();
            if (line.startsWith("#")) line = line.substring(1).trim();
            if (line.length() != 6) continue;
            try {
                colours.add(new Color(Integer.parseInt(line, 16)));
            } catch (NumberFormatException ignored) {
                // not a colour line
            }
        }
        return colours;
    }

    // "RRGGBB,RRGGBB,..." <-> colours (for the settings file).
    public static String toConfig(List<Color> colours) {
        StringBuilder sb = new StringBuilder();
        for (Color c : colours) {
            if (sb.length() > 0) sb.append(',');
            sb.append(String.format("%06X", c.getRGB() & 0xFFFFFF));
        }
        return sb.toString();
    }

    public static List<Color> fromConfig(String value) {
        return parseHex(java.util.Arrays.asList(value.split(",")));
    }
}
