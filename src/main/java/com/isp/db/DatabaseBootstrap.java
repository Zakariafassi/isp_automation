package com.isp.db;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.regex.Pattern;

/**
 * Démarrage de la couche de données :
 * <ol>
 *     <li>connexion au serveur MySQL et validation ;</li>
 *     <li>utilisation de la base existante, ou création si elle n'existe pas (jamais de suppression) ;</li>
 *     <li>ouverture de la connexion applicative ;</li>
 *     <li>migrations du schéma et vérification des tables.</li>
 * </ol>
 * Toute erreur est remontée sous forme de {@link DatabaseStartupException} classée.
 */
public final class DatabaseBootstrap {

    private static final Pattern DB_NAME = Pattern.compile("[A-Za-z0-9_]{1,64}");

    public record Result(String target, String serverVersion, boolean databaseCreated, SchemaMigrator.Report schema) {
    }

    private DatabaseBootstrap() {
    }

    public static boolean isValidDatabaseName(String name) {
        return name != null && DB_NAME.matcher(name).matches();
    }

    /** Vérifie uniquement que le serveur accepte les identifiants (aucune modification). */
    public static String checkServer(DatabaseConfig cfg) {
        try (Connection c = cfg.hasCustomUrl() ? Database.open(cfg) : Database.openServer(cfg)) {
            validate(c);
            return describeServer(c.getMetaData());
        } catch (SQLException | RuntimeException e) {
            throw DatabaseStartupException.classify(e, cfg);
        }
    }

    /** Démarre la base pour l'application ; remplace la configuration courante en cas de succès. */
    public static Result start(DatabaseConfig cfg) {
        try {
            boolean created = false;
            if (!cfg.hasCustomUrl()) {
                if (!isValidDatabaseName(cfg.getDatabase())) {
                    throw new DatabaseStartupException(DatabaseStartupException.Kind.UNKNOWN,
                            "Nom de base invalide : « " + cfg.getDatabase() + " » (lettres, chiffres et « _ » uniquement).", null);
                }
                created = ensureDatabase(cfg);
            }
            Database.configure(cfg);
            String version = Database.with(c -> {
                validate(c);
                return describeServer(c.getMetaData());
            });
            SchemaMigrator.Report report = Database.initSchema();
            return new Result(cfg.describe(), version, created, report);
        } catch (DataAccessException e) {
            Database.close();
            throw DatabaseStartupException.classify(e.getCause() != null ? e.getCause() : e, cfg);
        } catch (RuntimeException e) {
            Database.close();
            throw DatabaseStartupException.classify(e, cfg);
        } catch (SQLException e) {
            Database.close();
            throw DatabaseStartupException.classify(e, cfg);
        }
    }

    /** Crée la base si elle est absente ; renvoie vrai si elle vient d'être créée. */
    static boolean ensureDatabase(DatabaseConfig cfg) throws SQLException {
        try (Connection c = Database.openServer(cfg)) {
            validate(c);
            if (databaseExists(c, cfg.getDatabase())) {
                return false;
            }
            try (Statement st = c.createStatement()) {
                // nom validé par DB_NAME : pas d'injection possible
                st.execute("CREATE DATABASE IF NOT EXISTS `" + cfg.getDatabase()
                        + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            }
            return true;
        }
    }

    private static boolean databaseExists(Connection c, String name) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT SCHEMA_NAME FROM INFORMATION_SCHEMA.SCHEMATA WHERE SCHEMA_NAME = ?")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static void validate(Connection c) throws SQLException {
        if (!c.isValid(5)) {
            throw new SQLException("Le serveur ne répond pas au test de validité.", "08S01");
        }
    }

    private static String describeServer(DatabaseMetaData md) throws SQLException {
        return md.getDatabaseProductName() + " " + md.getDatabaseProductVersion();
    }
}
