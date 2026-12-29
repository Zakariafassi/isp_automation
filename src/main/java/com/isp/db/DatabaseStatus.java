package com.isp.db;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** État réel de la base (pour la page d'administration) : serveur, version du schéma, volumétrie. */
public record DatabaseStatus(
        String target,
        String serverVersion,
        String driverVersion,
        String catalog,
        int schemaVersion,
        int latestSchemaVersion,
        List<SchemaMigrator.AppliedVersion> history,
        Map<String, Long> tableRows,
        long pingMillis) {

    public static DatabaseStatus load() {
        DatabaseConfig cfg = Database.config();
        return Database.with(c -> {
            long t0 = System.nanoTime();
            if (!c.isValid(5)) {
                throw new SQLException("La connexion ne répond pas.", "08S01");
            }
            long ping = (System.nanoTime() - t0) / 1_000_000;
            DatabaseMetaData md = c.getMetaData();
            return new DatabaseStatus(
                    cfg == null ? "" : cfg.describe(),
                    md.getDatabaseProductName() + " " + md.getDatabaseProductVersion(),
                    md.getDriverName() + " " + md.getDriverVersion(),
                    c.getCatalog(),
                    SchemaMigrator.currentVersion(c),
                    SchemaMigrator.latestVersion(),
                    SchemaMigrator.history(c),
                    counts(c),
                    ping);
        });
    }

    private static Map<String, Long> counts(Connection c) throws SQLException {
        Map<String, Long> map = new LinkedHashMap<>();
        try (Statement st = c.createStatement()) {
            for (String table : SchemaMigrator.REQUIRED_TABLES) {
                try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
                    map.put(table, rs.next() ? rs.getLong(1) : 0L);
                }
            }
        }
        return map;
    }
}
