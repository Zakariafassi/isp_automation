package com.isp.ui;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Properties;

/** Thème clair / sombre, mémorisé dans les préférences de l'utilisateur. */
public final class Theme {

    private static final Path PREFS = System.getProperty("isp.prefs") != null
            ? Path.of(System.getProperty("isp.prefs"))
            : Path.of(System.getProperty("user.home"), ".isp-automation", "preferences.properties");
    private static boolean dark = loadPreference();
    private static boolean fontsLoaded;

    private Theme() {
    }

    /**
     * Enregistre la police d'affichage (Bahnschrift, fournie avec Windows 10+) auprès de JavaFX,
     * pour que la famille « Bahnschrift » des feuilles de style soit résolue. Sans elle, la police système s'applique.
     */
    public static void loadFonts() {
        if (fontsLoaded) {
            return;
        }
        fontsLoaded = true;
        String windir = System.getenv().getOrDefault("WINDIR", "C:\\Windows");
        Path font = Path.of(windir, "Fonts", "bahnschrift.ttf");
        if (Files.exists(font)) {
            javafx.scene.text.Font.loadFont(font.toUri().toString(), 13);
        }
    }

    public static boolean isDark() {
        return dark;
    }

    public static void toggle() {
        dark = !dark;
        savePreference();
    }

    public static List<String> stylesheets() {
        loadFonts();
        return List.of(css(dark ? "theme-dark.css" : "theme-light.css"), css("app.css"));
    }

    private static String css(String name) {
        return Objects.requireNonNull(Theme.class.getResource("styles/" + name), name).toExternalForm();
    }

    private static boolean loadPreference() {
        if (!Files.exists(PREFS)) {
            return false;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(PREFS)) {
            p.load(in);
        } catch (IOException e) {
            return false;
        }
        return "dark".equals(p.getProperty("theme"));
    }

    private static void savePreference() {
        Properties p = new Properties();
        p.setProperty("theme", dark ? "dark" : "light");
        try {
            Files.createDirectories(PREFS.getParent());
            try (OutputStream out = Files.newOutputStream(PREFS)) {
                p.store(out, "ISP Automation System - préférences");
            }
        } catch (IOException ignored) {
            // préférence non essentielle
        }
    }
}
