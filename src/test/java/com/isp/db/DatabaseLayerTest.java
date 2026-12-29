package com.isp.db;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.ConnectException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseLayerTest {

    // ---- configuration ----------------------------------------------------------------

    @Test
    void defaultsPointToLocalMySql() {
        DatabaseConfig c = DatabaseConfig.resolve(Path.of("does-not-exist.properties"), Map.of(), new Properties());
        assertEquals("localhost", c.getHost());
        assertEquals(3306, c.getPort());
        assertEquals("isp_automation", c.getDatabase());
        assertEquals("jdbc:mysql://localhost:3306/isp_automation", c.jdbcUrl());
        assertFalse(c.hasExternalSettings());
        assertEquals("", c.getPassword());
    }

    @Test
    void environmentOverridesFileAndSystemPropertiesOverrideEnvironment(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("database.properties");
        Files.writeString(f, "db.host=filehost\ndb.port=3307\ndb.name=fromfile\ndb.user=fileuser\ndb.password=filepwd\n");
        Properties sys = new Properties();
        sys.setProperty("isp.db.port", "3310");
        DatabaseConfig c = DatabaseConfig.resolve(f, Map.of("ISP_DB_USER", "envuser", "ISP_DB_PASSWORD", "envpwd"), sys);
        assertEquals("filehost", c.getHost());
        assertEquals("fromfile", c.getDatabase());
        assertEquals("envuser", c.getUser());
        assertEquals("envpwd", c.getPassword());
        assertEquals(3310, c.getPort());
        assertTrue(c.isExternal("password"));
        assertTrue(c.isExternal("port"));
        assertFalse(c.isExternal("host"));
        assertEquals(3, c.sources().size());
        assertFalse(c.describe().contains("envpwd"), "le mot de passe ne doit jamais apparaître dans la description");
    }

    @Test
    void savedFileRoundTrips(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("sub").resolve("database.properties");
        String previous = System.getProperty("isp.db.config");
        System.setProperty("isp.db.config", f.toString());
        try {
            DatabaseConfig c = new DatabaseConfig();
            c.setUser("isp_app");
            c.setPassword("s3cret");
            c.setDatabase("isp_test_db");
            c.save();
            assertTrue(Files.isRegularFile(f));
            assertFalse(Files.exists(f.resolveSibling("database.properties.tmp")));
            DatabaseConfig back = DatabaseConfig.fileOnly();
            assertEquals("isp_app", back.getUser());
            assertEquals("s3cret", back.getPassword());
            assertEquals("isp_test_db", back.getDatabase());
        } finally {
            if (previous == null) {
                System.clearProperty("isp.db.config");
            } else {
                System.setProperty("isp.db.config", previous);
            }
        }
    }

    @Test
    void databaseNameValidationPreventsInjection() {
        assertTrue(DatabaseBootstrap.isValidDatabaseName("isp_automation"));
        assertFalse(DatabaseBootstrap.isValidDatabaseName("isp`; DROP DATABASE x; --"));
        assertFalse(DatabaseBootstrap.isValidDatabaseName(""));
        assertFalse(DatabaseBootstrap.isValidDatabaseName(null));
    }

    // ---- classement des erreurs --------------------------------------------------------

    @Test
    void classifiesStoppedServer() {
        SQLException e = new SQLException("Communications link failure", "08S01", 0, new ConnectException("Connection refused"));
        assertEquals(DatabaseStartupException.Kind.SERVER_UNREACHABLE, DatabaseStartupException.classify(e, new DatabaseConfig()).kind());
    }

    @Test
    void classifiesWrongCredentials() {
        SQLException e = new SQLException("Access denied for user 'root'@'localhost' (using password: YES)", "28000", 1045);
        DatabaseConfig cfg = new DatabaseConfig();
        cfg.setPassword("bad");
        DatabaseStartupException d = DatabaseStartupException.classify(new DataAccessException("x", e), cfg);
        assertEquals(DatabaseStartupException.Kind.ACCESS_DENIED, d.kind());
        assertFalse(d.getMessage().contains("bad"));
    }

    @Test
    void classifiesMissingPrivileges() {
        SQLException e = new SQLException("Access denied for user 'app'@'localhost' to database 'isp'", "42000", 1044);
        assertEquals(DatabaseStartupException.Kind.INSUFFICIENT_PRIVILEGES,
                DatabaseStartupException.classify(e, new DatabaseConfig()).kind());
    }

    @Test
    void classifiesMissingDriver() {
        SQLException e = new SQLException("No suitable driver found for jdbc:mysql://x", "08001");
        assertEquals(DatabaseStartupException.Kind.DRIVER_MISSING, DatabaseStartupException.classify(e, new DatabaseConfig()).kind());
    }

    // ---- migrations --------------------------------------------------------------------

    private static Connection h2(String name) throws SQLException {
        return DriverManager.getConnection("jdbc:h2:mem:" + name + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
    }

    @Test
    void freshDatabaseIsMigratedOnceAndIdempotent() throws Exception {
        try (Connection c = h2("mig_fresh")) {
            SchemaMigrator.Report first = SchemaMigrator.migrate(c);
            assertEquals(0, first.previousVersion());
            assertEquals(SchemaMigrator.latestVersion(), first.currentVersion());
            assertEquals(SchemaMigrator.MIGRATIONS.size(), first.applied().size());

            SchemaMigrator.Report second = SchemaMigrator.migrate(c);
            assertFalse(second.changed());
            assertEquals(SchemaMigrator.latestVersion(), SchemaMigrator.currentVersion(c));
            assertEquals(SchemaMigrator.MIGRATIONS.size(), SchemaMigrator.history(c).size());
        }
    }

    @Test
    void existingDatabaseWithoutVersionTableKeepsItsData() throws Exception {
        try (Connection c = h2("mig_existing"); Statement st = c.createStatement()) {
            // base créée par une version antérieure de l'application (sans schema_version)
            for (String sql : SchemaMigrator.statements(SchemaMigrator.read("migrations/V1__schema_initial.sql"))) {
                st.execute(sql);
            }
            st.execute("INSERT INTO utilisateurs (nom, email, mot_de_passe, role, actif, date_creation) "
                    + "VALUES ('Existant', 'existant@isp.ma', 'x', 'ADMIN', TRUE, CURRENT_TIMESTAMP)");

            SchemaMigrator.Report r = SchemaMigrator.migrate(c);
            assertEquals(0, r.previousVersion());
            assertEquals(SchemaMigrator.latestVersion(), SchemaMigrator.currentVersion(c));
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM utilisateurs WHERE email = 'existant@isp.ma'")) {
                assertTrue(rs.next());
                assertEquals(1, rs.getInt(1), "les données existantes doivent être conservées");
            }
        }
    }

    @Test
    void newerSchemaIsRefusedWithoutChanges() throws Exception {
        try (Connection c = h2("mig_newer"); Statement st = c.createStatement()) {
            SchemaMigrator.migrate(c);
            st.execute("INSERT INTO schema_version (version, description, installed_on) VALUES (999, 'future', CURRENT_TIMESTAMP)");
            DatabaseStartupException e = assertThrows(DatabaseStartupException.class, () -> SchemaMigrator.migrate(c));
            assertEquals(DatabaseStartupException.Kind.SCHEMA_TOO_NEW, e.kind());
        }
    }

    @Test
    void missingTableIsReportedNotRecreated() throws Exception {
        try (Connection c = h2("mig_missing"); Statement st = c.createStatement()) {
            SchemaMigrator.migrate(c);
            st.execute("DROP TABLE journal_activite");
            DatabaseStartupException e = assertThrows(DatabaseStartupException.class, () -> SchemaMigrator.migrate(c));
            assertEquals(DatabaseStartupException.Kind.SCHEMA_INVALID, e.kind());
            assertTrue(e.getMessage().contains("journal_activite"));
        }
    }

    @Test
    void bootstrapWithCustomUrlConnectsAndMigrates() {
        DatabaseConfig cfg = new DatabaseConfig();
        cfg.setUrl("jdbc:h2:mem:boot_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        cfg.setUser("sa");
        DatabaseBootstrap.Result r = DatabaseBootstrap.start(cfg);
        assertFalse(r.databaseCreated());
        assertEquals(SchemaMigrator.latestVersion(), r.schema().currentVersion());
        assertTrue(r.serverVersion().startsWith("H2"));
        DatabaseStatus s = DatabaseStatus.load();
        assertEquals(SchemaMigrator.REQUIRED_TABLES.size(), s.tableRows().size());
    }

    @Test
    void bootstrapReportsUnreachableServer() {
        DatabaseConfig cfg = new DatabaseConfig();
        cfg.setHost("127.0.0.1");
        cfg.setPort(1); // aucun serveur
        DatabaseStartupException e = assertThrows(DatabaseStartupException.class, () -> DatabaseBootstrap.start(cfg));
        assertEquals(DatabaseStartupException.Kind.SERVER_UNREACHABLE, e.kind());
    }
}
