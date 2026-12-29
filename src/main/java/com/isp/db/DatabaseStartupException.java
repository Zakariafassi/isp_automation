package com.isp.db;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.sql.SQLException;

/**
 * Échec du démarrage de la base de données, classé par cause pour afficher
 * un écran d'aide adapté (serveur arrêté, identifiants refusés...).
 */
public class DatabaseStartupException extends RuntimeException {

    public enum Kind {
        /** Le serveur MySQL ne répond pas (service arrêté, mauvais hôte/port, pare-feu). */
        SERVER_UNREACHABLE,
        /** Identifiant ou mot de passe refusé par MySQL. */
        ACCESS_DENIED,
        /** Connexion acceptée mais droits insuffisants sur la base. */
        INSUFFICIENT_PRIVILEGES,
        /** La base a été mise à jour par une version plus récente de l'application. */
        SCHEMA_TOO_NEW,
        /** La structure de la base est incomplète ou incohérente. */
        SCHEMA_INVALID,
        /** Pilote JDBC introuvable. */
        DRIVER_MISSING,
        UNKNOWN
    }

    private final Kind kind;

    public DatabaseStartupException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    /** Détail technique (message d'origine du serveur ou du pilote). */
    public String technicalDetail() {
        Throwable root = getCause();
        if (root == null) {
            return getMessage();
        }
        StringBuilder sb = new StringBuilder();
        Throwable t = root;
        int depth = 0;
        while (t != null && depth++ < 4) {
            if (sb.length() > 0) {
                sb.append("\n  causé par : ");
            }
            sb.append(t.getClass().getSimpleName());
            if (t instanceof SQLException s) {
                sb.append(" [SQLState ").append(s.getSQLState()).append(", code ").append(s.getErrorCode()).append(']');
            }
            if (t.getMessage() != null) {
                sb.append(" : ").append(firstLine(t.getMessage()));
            }
            t = t.getCause() == t ? null : t.getCause();
        }
        return sb.toString();
    }

    private static String firstLine(String s) {
        int i = s.indexOf('\n');
        return i < 0 ? s : s.substring(0, i);
    }

    /** Classe une erreur de connexion ou d'initialisation. */
    public static DatabaseStartupException classify(Throwable error, DatabaseConfig cfg) {
        if (error instanceof DatabaseStartupException d) {
            return d;
        }
        String target = cfg == null ? "" : (cfg.hasCustomUrl() ? cfg.getUrl() : cfg.getHost() + ":" + cfg.getPort());
        SQLException sql = find(error, SQLException.class);
        int code = sql == null ? 0 : sql.getErrorCode();
        String state = sql == null || sql.getSQLState() == null ? "" : sql.getSQLState();

        if (code == 1045 || "28000".equals(state)) {
            boolean noPassword = cfg != null && cfg.getPassword().isEmpty();
            String user = cfg == null ? "" : cfg.getUser();
            return new DatabaseStartupException(Kind.ACCESS_DENIED, noPassword
                    ? "MySQL a refusé la connexion de l'utilisateur « " + user + " » sans mot de passe."
                    : "MySQL a refusé l'identifiant ou le mot de passe de l'utilisateur « " + user + " ».", error);
        }
        if (code == 1044 || code == 1142 || code == 1227 || code == 1410) {
            return new DatabaseStartupException(Kind.INSUFFICIENT_PRIVILEGES,
                    "L'utilisateur MySQL « " + (cfg == null ? "" : cfg.getUser()) + " » n'a pas les droits nécessaires sur la base « "
                            + (cfg == null ? "" : cfg.getDatabase()) + " ».", error);
        }
        if (sql != null && sql.getMessage() != null && sql.getMessage().contains("No suitable driver")) {
            return new DatabaseStartupException(Kind.DRIVER_MISSING, "Pilote MySQL introuvable.", error);
        }
        if (state.startsWith("08") || find(error, ConnectException.class) != null
                || find(error, UnknownHostException.class) != null || find(error, NoRouteToHostException.class) != null
                || find(error, SocketTimeoutException.class) != null) {
            return new DatabaseStartupException(Kind.SERVER_UNREACHABLE,
                    "Le serveur MySQL ne répond pas" + (target.isEmpty() ? "." : " sur " + target + "."), error);
        }
        String msg = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
        return new DatabaseStartupException(Kind.UNKNOWN, "Impossible d'initialiser la base de données : " + msg, error);
    }

    private static <T extends Throwable> T find(Throwable t, Class<T> type) {
        int depth = 0;
        while (t != null && depth++ < 12) {
            if (type.isInstance(t)) {
                return type.cast(t);
            }
            if (t instanceof SQLException s && s.getNextException() != null && type.isInstance(s.getNextException())) {
                return type.cast(s.getNextException());
            }
            t = t.getCause() == t ? null : t.getCause();
        }
        return null;
    }
}
