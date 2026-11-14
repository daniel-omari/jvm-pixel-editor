package com.danielomari.pixeleditor.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

/**
 * User settings (theme, panel sizes, palette, first-run flags), kept in
 * ~/.pixeleditor/editor.properties. That folder doesn't depend on the working
 * directory, so settings behave the same from Gradle, a bare JAR or the installed app.
 *
 * Settings are a convenience, never a reason to stop the editor: if the file can't be
 * read the defaults are used, and if it can't be written the change just lasts until exit.
 */
public final class Configuration {
    private static final String FILE_NAME = "editor.properties";

    private static Configuration instance;
    private final Properties properties = new Properties();

    private Configuration() {
        File file = settingsFile();
        if (!file.isFile()) {
            return; // first run: nothing saved yet
        }
        try (InputStream in = new FileInputStream(file)) {
            properties.load(in);
        } catch (IOException | IllegalArgumentException e) {
            // Unreadable or corrupt: start from the defaults.
            properties.clear();
        }
    }

    public static synchronized Configuration getInstance() {
        if (instance == null) {
            instance = new Configuration();
        }
        return instance;
    }

    private static File settingsFile() {
        return new File(new File(System.getProperty("user.home"), ".pixeleditor"), FILE_NAME);
    }

    public boolean is(String key, boolean defaultValue) {
        return Boolean.parseBoolean(properties.getProperty(key, String.valueOf(defaultValue)));
    }

    public void putBoolean(String key, boolean value) {
        properties.setProperty(key, String.valueOf(value));
    }

    public String getString(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue);
    }

    public void putString(String key, String value) {
        properties.setProperty(key, value);
    }

    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(properties.getProperty(key, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public void putInt(String key, int value) {
        properties.setProperty(key, String.valueOf(value));
    }

    /** Writes the settings to disk. Returns false if they couldn't be saved. */
    public boolean save() {
        File file = settingsFile();
        File folder = file.getParentFile();
        if (!folder.isDirectory() && !folder.mkdirs()) {
            return false;
        }
        try (OutputStream out = new FileOutputStream(file)) {
            properties.store(out, "Pixel Editor settings");
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
