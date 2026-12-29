package com.isp.db;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

/**
 * Paramètres de connexion MySQL.
 * <p>
 * Aucune information d'identification n'est écrite dans le code source. Les valeurs sont résolues
 * par couches, la dernière l'emportant :
 * <ol>
 *     <li>valeurs par défaut : {@code localhost:3306/isp_automation}, utilisateur {@code root} ;</li>
 *     <li>fichier {@code ~/.isp-automation/database.properties} (ou celui indiqué par {@code -Disp.db.config}) ;</li>
 *     <li>variables d'environnement {@code ISP_DB_HOST, ISP_DB_PORT, ISP_DB_NAME, ISP_DB_USER, ISP_DB_PASSWORD, ISP_DB_URL} ;</li>
 *     <li>propriétés système {@code -Disp.db.host}, {@code -Disp.db.port}, {@code -Disp.db.name}, {@code -Disp.db.user},
 *     {@code -Disp.db.password}, {@code -Disp.db.url}.</li>
 * </ol>
 * Le fichier est enregistré avec des droits limités à l'utilisateur courant.
 */
public final class DatabaseConfig {

    public static final String DEFAULT_HOST = "localhost";
    public static final int DEFAULT_PORT = 3306;
    public static final String DEFAULT_DATABASE = "isp_automation";
    public static final String DEFAULT_USER = "root";

    /** Clés du fichier de configuration et suffixes des propriétés système ({@code isp.db.*}). */
    private static final List<String> KEYS = List.of("host", "port", "name", "user", "password", "url");

    private String host = DEFAULT_HOST;
    private int port = DEFAULT_PORT;
    private String database = DEFAULT_DATABASE;
    private String user = DEFAULT_USER;
    private String password = "";
    /** URL JDBC complète facultative : remplace host/port/database (tests, configurations avancées). */
    private String url = "";

    /** Origines des valeurs effectives (fichier, variables d'environnement, propriétés système). */
    private final Set<String> sources = new LinkedHashSet<>();
    /** Clés imposées par l'environnement ou la ligne de commande : non modifiables depuis l'interface. */
    private final Set<String> externalKeys = new LinkedHashSet<>();

    public static Path file() {
        String custom = System.getProperty("isp.db.config");
        if (custom != null && !custom.isBlank()) {
            return Path.of(custom);
        }
        return Path.of(System.getProperty("user.home"), ".isp-automation", "database.properties");
    }

    /** Configuration effective de l'application (fichier + environnement + propriétés système). */
    public static DatabaseConfig resolve() {
        return resolve(file(), System.getenv(), System.getProperties());
    }

    /**
     * Valeurs du seul fichier (sans environnement) : base des modifications enregistrées depuis
     * l'interface, pour ne jamais recopier dans le fichier un secret fourni par l'environnement.
     */
    public static DatabaseConfig fileOnly() {
        return resolve(file(), Map.of(), new Properties());
    }

    /** Variante testable de {@link #resolve()}. */
    static DatabaseConfig resolve(Path file, Map<String, String> env, Properties sys) {
        DatabaseConfig c = new DatabaseConfig();
        readFile(file).ifPresent(p -> {
            c.apply(p::getProperty, "db.", false);
            c.sources.add("fichier " + file);
        });
        if (c.apply(k -> env.get("ISP_DB_" + envName(k)), "", true)) {
            c.sources.add("variables d'environnement ISP_DB_*");
        }
        if (c.apply(sys::getProperty, "isp.db.", true)) {
            c.sources.add("propriétés système -Disp.db.*");
        }
        if (c.sources.isEmpty()) {
            c.sources.add("valeurs par défaut");
        }
        return c;
    }

    private static String envName(String key) {
        return key.toUpperCase();
    }

    private interface Lookup {
        String get(String key);
    }

    /** Applique les valeurs trouvées ; renvoie vrai si au moins une valeur a été lue. */
    private boolean apply(Lookup lookup, String prefix, boolean external) {
        boolean any = false;
        for (String key : KEYS) {
            String v = lookup.get(prefix + key);
            if (v == null || (v.isBlank() && !key.equals("password"))) {
                continue;
            }
            any = true;
            if (external) {
                externalKeys.add(key);
            }
            switch (key) {
                case "host" -> host = v.trim();
                case "port" -> {
                    try {
                        port = Integer.parseInt(v.trim());
                    } catch (NumberFormatException ignored) {
                        // on conserve le port précédent
                    }
                }
                case "name" -> database = v.trim();
                case "user" -> user = v.trim();
                case "password" -> password = v;
                case "url" -> url = v.trim();
                default -> { }
            }
        }
        return any;
    }

    private static Optional<Properties> readFile(Path f) {
        if (f == null || !Files.isRegularFile(f)) {
            return Optional.empty();
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(in);
            return Optional.of(p);
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /** Vrai si un fichier de configuration a déjà été enregistré. */
    public static boolean fileExists() {
        return Files.isRegularFile(file());
    }

    /** Enregistre les paramètres dans le fichier de configuration, lisible uniquement par l'utilisateur courant. */
    public void save() throws IOException {
        Path f = file();
        if (f.getParent() != null) {
            Files.createDirectories(f.getParent());
        }
        Properties p = new Properties();
        p.setProperty("db.host", host);
        p.setProperty("db.port", String.valueOf(port));
        p.setProperty("db.name", database);
        p.setProperty("db.user", user);
        p.setProperty("db.password", password);
        if (url != null && !url.isBlank()) {
            p.setProperty("db.url", url);
        }
        Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
        try (OutputStream out = Files.newOutputStream(tmp)) {
            p.store(out, "ISP Automation System - connexion MySQL (fichier privé, ne pas partager)");
        }
        restrictToOwner(tmp);
        Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        restrictToOwner(f);
    }

    /** Limite l'accès au fichier à son propriétaire (ACL Windows ou droits POSIX 600). Au mieux. */
    static void restrictToOwner(Path f) {
        try {
            PosixFileAttributeView posix = Files.getFileAttributeView(f, PosixFileAttributeView.class);
            if (posix != null) {
                posix.setPermissions(PosixFilePermissions.fromString("rw-------"));
                return;
            }
            AclFileAttributeView acl = Files.getFileAttributeView(f, AclFileAttributeView.class);
            if (acl != null) {
                UserPrincipal owner = acl.getOwner();
                AclEntry entry = AclEntry.newBuilder()
                        .setType(AclEntryType.ALLOW)
                        .setPrincipal(owner)
                        .setPermissions(EnumSet.allOf(AclEntryPermission.class))
                        .build();
                acl.setAcl(List.of(entry));
            }
        } catch (IOException | UnsupportedOperationException | SecurityException ignored) {
            // le dossier personnel reste protégé par le système
        }
    }

    public boolean hasCustomUrl() {
        return url != null && !url.isBlank();
    }

    /** URL JDBC vers la base de l'application. */
    public String jdbcUrl() {
        if (hasCustomUrl()) {
            return url;
        }
        return serverUrl() + database;
    }

    /** URL JDBC vers le serveur, sans base sélectionnée (création / vérification de la base). */
    public String serverUrlWithoutDatabase() {
        return serverUrl();
    }

    private String serverUrl() {
        return "jdbc:mysql://" + host + ":" + port + "/";
    }

    /** Options communes du pilote MySQL (sans mot de passe). */
    public Properties driverProperties() {
        Properties p = new Properties();
        p.setProperty("user", user);
        p.setProperty("password", password);
        if (!hasCustomUrl()) {
            p.setProperty("useUnicode", "true");
            p.setProperty("characterEncoding", "UTF-8");
            p.setProperty("allowPublicKeyRetrieval", "true");
            p.setProperty("sslMode", "PREFERRED");
            p.setProperty("connectTimeout", "5000");
            p.setProperty("socketTimeout", "60000");
            p.setProperty("tcpKeepAlive", "true");
        }
        return p;
    }

    /** Description lisible (sans mot de passe). */
    public String describe() {
        if (hasCustomUrl()) {
            return url;
        }
        return user + "@" + host + ":" + port + "/" + database;
    }

    public List<String> sources() {
        return List.copyOf(sources);
    }

    public boolean isExternal(String key) {
        return externalKeys.contains(key);
    }

    public boolean hasExternalSettings() {
        return !externalKeys.isEmpty();
    }

    public DatabaseConfig copy() {
        DatabaseConfig c = new DatabaseConfig();
        c.host = host;
        c.port = port;
        c.database = database;
        c.user = user;
        c.password = password;
        c.url = url;
        c.sources.addAll(sources);
        c.externalKeys.addAll(externalKeys);
        return c;
    }

    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }
    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }
    public String getDatabase() { return database; }
    public void setDatabase(String database) { this.database = database; }
    public String getUser() { return user; }
    public void setUser(String user) { this.user = user; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password == null ? "" : password; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url == null ? "" : url; }
}
