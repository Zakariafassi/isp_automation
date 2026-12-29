package com.isp.db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Détection et démarrage du service Windows MySQL local (MySQL80, MySQL2610...).
 * Sans effet sur les autres systèmes.
 */
public final class MySqlService {

    public record Info(String name, String status) {
        public boolean running() {
            return "Running".equalsIgnoreCase(status);
        }

        public String statusLabel() {
            return switch (status) {
                case "Running" -> "démarré";
                case "Stopped" -> "arrêté";
                case "StartPending" -> "en cours de démarrage";
                case "StopPending" -> "en cours d'arrêt";
                case "Paused" -> "en pause";
                default -> status;
            };
        }
    }

    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_.\\-]{1,80}");

    private MySqlService() {
    }

    public static boolean supported() {
        return System.getProperty("os.name", "").toLowerCase().startsWith("windows");
    }

    /** Services Windows dont le nom commence par « MySQL ». */
    public static List<Info> detect() {
        List<Info> list = new ArrayList<>();
        if (!supported()) {
            return list;
        }
        List<String> lines = run(List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-Command",
                "Get-Service -Name 'MySQL*' -ErrorAction SilentlyContinue | ForEach-Object { $_.Name + '|' + $_.Status }"), 8);
        for (String line : lines) {
            int i = line.indexOf('|');
            if (i > 0) {
                String name = line.substring(0, i).trim();
                if (SAFE_NAME.matcher(name).matches()) {
                    list.add(new Info(name, line.substring(i + 1).trim()));
                }
            }
        }
        return list;
    }

    /** Service à mettre en avant : de préférence un service arrêté (cause probable). */
    public static Optional<Info> primary() {
        List<Info> all = detect();
        return all.stream().filter(i -> !i.running()).findFirst().or(() -> all.stream().findFirst());
    }

    public static String startCommand(String serviceName) {
        return "net start " + serviceName;
    }

    /**
     * Démarre le service avec élévation de privilèges : Windows affiche la fenêtre
     * de contrôle de compte d'utilisateur (UAC), l'utilisateur garde la décision.
     */
    public static void startElevated(String serviceName) throws IOException {
        if (!supported() || !SAFE_NAME.matcher(serviceName).matches()) {
            throw new IOException("Démarrage automatique non disponible.");
        }
        List<String> out = run(List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-Command",
                "try { Start-Process -FilePath 'net.exe' -ArgumentList 'start','" + serviceName + "' -Verb RunAs -WindowStyle Hidden -Wait "
                        + "-ErrorAction Stop; 'OK' } catch { 'ERR|' + $_.Exception.Message }"), 120);
        for (String line : out) {
            if (line.startsWith("ERR|")) {
                throw new IOException("Le service n'a pas été démarré : " + line.substring(4));
            }
        }
    }

    private static List<String> run(List<String> command, int timeoutSeconds) {
        List<String> lines = new ArrayList<>();
        try {
            Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    if (!line.isBlank()) {
                        lines.add(line.trim());
                    }
                }
            }
            if (!p.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                p.destroyForcibly();
            }
        } catch (IOException e) {
            // PowerShell indisponible : pas de détection
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return lines;
    }
}
