package com.isp.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Point d'accès unique à la base de données.
 * <p>
 * Une seule connexion JDBC est partagée et protégée par un verrou réentrant :
 * l'application est mono-poste et toutes les requêtes sont exécutées par un
 * thread de travail (voir {@code com.isp.ui.components.Async}).
 */
public final class Database {

    private static final ReentrantLock LOCK = new ReentrantLock();
    private static DatabaseConfig config;
    private static Connection connection;

    private Database() {
    }

    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection c) throws SQLException;
    }

    public static void configure(DatabaseConfig cfg) {
        LOCK.lock();
        try {
            close();
            config = cfg;
        } finally {
            LOCK.unlock();
        }
    }

    public static DatabaseConfig config() {
        return config;
    }

    public static boolean isConfigured() {
        return config != null;
    }

    /** Ouvre une connexion de test, sans modifier la configuration courante. */
    public static void testConnection(DatabaseConfig cfg) throws SQLException {
        try (Connection c = open(cfg)) {
            if (!c.isValid(5)) {
                throw new SQLException("La connexion ne répond pas.");
            }
        }
    }

    static Connection open(DatabaseConfig cfg) throws SQLException {
        return DriverManager.getConnection(cfg.jdbcUrl(), cfg.driverProperties());
    }

    /** Connexion au serveur sans base sélectionnée (vérification / création de la base). */
    static Connection openServer(DatabaseConfig cfg) throws SQLException {
        return DriverManager.getConnection(cfg.serverUrlWithoutDatabase(), cfg.driverProperties());
    }

    private static Connection connection() throws SQLException {
        if (config == null) {
            throw new SQLException("Base de données non configurée.");
        }
        if (connection == null || connection.isClosed() || !connection.isValid(3)) {
            connection = open(config);
        }
        return connection;
    }

    /** Exécute un travail avec la connexion partagée (sans transaction explicite). */
    public static <T> T with(SqlWork<T> work) {
        LOCK.lock();
        try {
            return work.run(connection());
        } catch (SQLException e) {
            throw DataAccessException.from(e);
        } finally {
            LOCK.unlock();
        }
    }

    /**
     * Exécute un travail dans une transaction : validée si tout réussit,
     * annulée en cas d'exception. Les transactions imbriquées rejoignent la transaction englobante.
     */
    public static <T> T tx(SqlWork<T> work) {
        LOCK.lock();
        Connection c = null;
        boolean outer = false;
        try {
            c = connection();
            outer = c.getAutoCommit();
            if (outer) {
                c.setAutoCommit(false);
            }
            T result = work.run(c);
            if (outer) {
                c.commit();
            }
            return result;
        } catch (SQLException e) {
            rollback(c, outer);
            throw DataAccessException.from(e);
        } catch (RuntimeException e) {
            rollback(c, outer);
            throw e;
        } finally {
            if (outer && c != null) {
                try {
                    c.setAutoCommit(true);
                } catch (SQLException ignored) {
                    // connexion probablement perdue : elle sera rouverte
                }
            }
            LOCK.unlock();
        }
    }

    public static void tx(Runnable work) {
        tx(c -> {
            work.run();
            return null;
        });
    }

    private static void rollback(Connection c, boolean outer) {
        if (c != null && outer) {
            try {
                c.rollback();
            } catch (SQLException ignored) {
                // rien de plus à faire
            }
        }
    }

    /**
     * Met le schéma à jour (migrations versionnées, sans perte de données).
     * Voir {@link SchemaMigrator}.
     */
    public static SchemaMigrator.Report initSchema() {
        return with(SchemaMigrator::migrate);
    }

    public static void close() {
        LOCK.lock();
        try {
            if (connection != null) {
                connection.close();
            }
        } catch (SQLException ignored) {
            // fermeture silencieuse
        } finally {
            connection = null;
            LOCK.unlock();
        }
    }
}
