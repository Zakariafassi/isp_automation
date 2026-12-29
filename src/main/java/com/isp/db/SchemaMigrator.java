package com.isp.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Gestion versionnée du schéma.
 * <p>
 * Chaque migration est un script SQL de {@code com/isp/db/migrations}, appliqué une seule fois
 * puis enregistré dans la table {@code schema_version}. Les données existantes ne sont jamais
 * supprimées : la V1 utilise {@code CREATE TABLE IF NOT EXISTS}, si bien qu'une base créée par une
 * version antérieure de l'application est simplement « marquée » en V1.
 * <p>
 * Pour faire évoluer le schéma : ajouter un fichier {@code V2__description.sql} et l'inscrire dans
 * {@link #MIGRATIONS}. Ne jamais modifier une migration déjà livrée.
 */
public final class SchemaMigrator {

    public record Migration(int version, String description, String resource) {
    }

    public record Report(int previousVersion, int currentVersion, List<Migration> applied) {
        public boolean changed() {
            return !applied.isEmpty();
        }
    }

    public record AppliedVersion(int version, String description, LocalDateTime installedOn) {
    }

    /** Migrations connues, par ordre de version. */
    static final List<Migration> MIGRATIONS = List.of(
            new Migration(1, "Schéma initial", "migrations/V1__schema_initial.sql"),
            new Migration(2, "Suppression des rôles commercial et financier",
                    "migrations/V2__suppression_roles_commercial_financier.sql")
    );

    /** Tables indispensables au fonctionnement de l'application. */
    public static final List<String> REQUIRED_TABLES = List.of(
            "utilisateurs", "clients", "offres", "abonnements", "factures", "paiements",
            "equipements", "alertes", "tickets", "journal_activite");

    private SchemaMigrator() {
    }

    public static int latestVersion() {
        return MIGRATIONS.get(MIGRATIONS.size() - 1).version();
    }

    /** Applique les migrations manquantes puis vérifie la présence des tables. */
    public static Report migrate(Connection c) throws SQLException {
        ensureVersionTable(c);
        int current = currentVersion(c);
        if (current > latestVersion()) {
            throw new DatabaseStartupException(DatabaseStartupException.Kind.SCHEMA_TOO_NEW,
                    "La base de données est en version " + current + " alors que cette application ne connaît que la version "
                            + latestVersion() + ". Mettez à jour l'application.", null);
        }
        List<Migration> applied = new ArrayList<>();
        for (Migration m : MIGRATIONS) {
            if (m.version() <= current) {
                continue;
            }
            apply(c, m);
            applied.add(m);
        }
        verify(c);
        return new Report(current, Math.max(current, latestVersion()), applied);
    }

    private static void ensureVersionTable(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS schema_version ("
                    + "version INT PRIMARY KEY, "
                    + "description VARCHAR(200) NOT NULL, "
                    + "installed_on DATETIME NOT NULL)");
        }
    }

    public static int currentVersion(Connection c) throws SQLException {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_version")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    public static List<AppliedVersion> history(Connection c) throws SQLException {
        List<AppliedVersion> list = new ArrayList<>();
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT version, description, installed_on FROM schema_version ORDER BY version")) {
            while (rs.next()) {
                Timestamp ts = rs.getTimestamp(3);
                list.add(new AppliedVersion(rs.getInt(1), rs.getString(2), ts == null ? null : ts.toLocalDateTime()));
            }
        }
        return list;
    }

    private static void apply(Connection c, Migration m) throws SQLException {
        List<String> statements = statements(read(m.resource()));
        boolean auto = c.getAutoCommit();
        c.setAutoCommit(false);
        try (Statement st = c.createStatement()) {
            for (String sql : statements) {
                st.execute(sql);
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO schema_version (version, description, installed_on) VALUES (?, ?, ?)")) {
                ps.setInt(1, m.version());
                ps.setString(2, m.description());
                ps.setTimestamp(3, Timestamp.valueOf(LocalDateTime.now().withNano(0)));
                ps.executeUpdate();
            }
            c.commit();
        } catch (SQLException e) {
            // Remarque : sous MySQL, les instructions DDL sont validées implicitement.
            // Les scripts de migration doivent donc rester ré-exécutables (IF NOT EXISTS...).
            c.rollback();
            throw new SQLException("Échec de la migration V" + m.version() + " (" + m.description() + ") : " + e.getMessage(),
                    e.getSQLState(), e.getErrorCode(), e);
        } finally {
            c.setAutoCommit(auto);
        }
    }

    /** Vérifie que toutes les tables nécessaires sont accessibles. */
    static void verify(Connection c) throws SQLException {
        List<String> missing = new ArrayList<>();
        try (Statement st = c.createStatement()) {
            for (String table : REQUIRED_TABLES) {
                try (ResultSet ignored = st.executeQuery("SELECT 1 FROM " + table + " WHERE 1 = 0")) {
                    // table présente
                } catch (SQLException e) {
                    if (e.getErrorCode() == 1142) {
                        throw e; // droits insuffisants : remonté tel quel pour être classé
                    }
                    missing.add(table);
                }
            }
        }
        if (!missing.isEmpty()) {
            throw new DatabaseStartupException(DatabaseStartupException.Kind.SCHEMA_INVALID,
                    "Tables manquantes dans la base : " + String.join(", ", missing) + ".", null);
        }
    }

    static String read(String resource) {
        try (InputStream in = SchemaMigrator.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Script de migration introuvable : " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Lecture du script " + resource + " impossible", e);
        }
    }

    /** Découpe un script en instructions (commentaires « -- » ignorés, séparateur « ; »). */
    static List<String> statements(String script) {
        StringBuilder clean = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.trim().startsWith("--")) {
                clean.append(line).append('\n');
            }
        }
        List<String> out = new ArrayList<>();
        for (String sql : clean.toString().split(";")) {
            if (!sql.isBlank()) {
                out.add(sql.trim());
            }
        }
        return out;
    }
}
