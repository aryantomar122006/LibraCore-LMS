package com.library.database;

import com.library.util.LibraryException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.stream.Collectors;

/**
 * Manages JDBC connections and schema initialization for both SQLite (local/desktop)
 * and PostgreSQL (production/Render).
 */
public class DatabaseManager {

    private static final String DEFAULT_DB_FILE = "library.db";
    private static final String SQLITE_SCHEMA_RESOURCE = "/db/schema.sql";
    private static final String POSTGRES_SCHEMA_RESOURCE = "/db/schema-postgres.sql";

    public enum Engine {
        SQLITE("sqlite"),
        POSTGRESQL("postgresql");

        private final String label;

        Engine(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private final Engine engine;
    private final String jdbcUrl;
    private final String databasePath;
    private final String username;
    private final String password;

    public DatabaseManager() {
        this(Path.of(DEFAULT_DB_FILE).toAbsolutePath().toString());
    }

    public DatabaseManager(String sqliteFilePath) {
        this.engine = Engine.SQLITE;
        this.databasePath = sqliteFilePath;
        this.jdbcUrl = "jdbc:sqlite:" + sqliteFilePath;
        this.username = null;
        this.password = null;
    }

    private DatabaseManager(Engine engine, String jdbcUrl, String databasePath, String username, String password) {
        this.engine = engine;
        this.jdbcUrl = jdbcUrl;
        this.databasePath = databasePath;
        this.username = username;
        this.password = password;
    }

    /**
     * Resolves either a PostgreSQL URL (including Render's postgres:// format) or a local SQLite file.
     */
    public static DatabaseManager fromConfig(String configuredUrl,
                                             String sqliteFallbackPath,
                                             String explicitUsername,
                                             String explicitPassword) {
        if (configuredUrl == null || configuredUrl.isBlank()) {
            String path = (sqliteFallbackPath == null || sqliteFallbackPath.isBlank())
                    ? Path.of(DEFAULT_DB_FILE).toAbsolutePath().toString()
                    : Path.of(sqliteFallbackPath.trim()).toAbsolutePath().toString();
            return new DatabaseManager(path);
        }

        String trimmed = configuredUrl.trim();
        if (trimmed.startsWith("jdbc:sqlite:")) {
            String filePart = trimmed.substring("jdbc:sqlite:".length());
            return new DatabaseManager(Engine.SQLITE, trimmed, filePart, null, null);
        }

        if (trimmed.startsWith("jdbc:postgresql://")) {
            return new DatabaseManager(Engine.POSTGRESQL, trimmed, trimmed,
                    blankToNull(explicitUsername), blankToNull(explicitPassword));
        }

        if (trimmed.startsWith("postgres://") || trimmed.startsWith("postgresql://")) {
            return parsePostgresUri(trimmed, explicitUsername, explicitPassword);
        }

        // Treat bare file path as SQLite
        return new DatabaseManager(Path.of(trimmed).toAbsolutePath().toString());
    }

    private static DatabaseManager parsePostgresUri(String rawUri, String fallbackUser, String fallbackPass) {
        try {
            URI uri = URI.create(rawUri);
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                throw new LibraryException("Invalid PostgreSQL DATABASE_URL: missing host.");
            }
            int port = uri.getPort();
            String path = uri.getPath() == null ? "" : uri.getPath();
            String query = uri.getRawQuery();

            StringBuilder jdbc = new StringBuilder("jdbc:postgresql://").append(host);
            if (port > 0) {
                jdbc.append(":").append(port);
            }
            jdbc.append(path);
            if (query != null && !query.isBlank()) {
                jdbc.append("?").append(query);
            }

            String user = blankToNull(fallbackUser);
            String pass = blankToNull(fallbackPass);
            String userInfo = uri.getRawUserInfo();
            if (userInfo != null && !userInfo.isBlank()) {
                int colonIdx = userInfo.indexOf(':');
                if (colonIdx >= 0) {
                    user = URLDecoder.decode(userInfo.substring(0, colonIdx), StandardCharsets.UTF_8);
                    pass = URLDecoder.decode(userInfo.substring(colonIdx + 1), StandardCharsets.UTF_8);
                } else {
                    user = URLDecoder.decode(userInfo, StandardCharsets.UTF_8);
                }
            }
            String displayLocation = host + (port > 0 ? ":" + port : "") + path;
            return new DatabaseManager(Engine.POSTGRESQL, jdbc.toString(), displayLocation, user, pass);
        } catch (IllegalArgumentException ex) {
            throw new LibraryException("Invalid DATABASE_URL format: " + ex.getMessage(), ex);
        }
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }

    public Engine getEngine() {
        return engine;
    }

    public boolean isPostgres() {
        return engine == Engine.POSTGRESQL;
    }

    public String getDatabasePath() {
        return databasePath;
    }

    /**
     * Opens a new JDBC connection configured for the active database engine.
     */
    public Connection getConnection() throws SQLException {
        Connection connection = (username != null)
                ? DriverManager.getConnection(jdbcUrl, username, password)
                : DriverManager.getConnection(jdbcUrl);
        if (!isPostgres()) {
            try (Statement pragmaStmt = connection.createStatement()) {
                pragmaStmt.execute("PRAGMA foreign_keys = ON");
                pragmaStmt.execute("PRAGMA busy_timeout = 5000");
            }
        }
        return connection;
    }

    /**
     * Prepares an INSERT statement that returns generated primary keys on both SQLite and PostgreSQL.
     */
    public PreparedStatement prepareInsert(Connection conn, String sql) throws SQLException {
        if (isPostgres()) {
            return conn.prepareStatement(sql, new String[]{"id"});
        }
        return conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
    }

    /**
     * Creates all required tables and indexes if they do not exist yet.
     */
    public void initializeDatabase() {
        String resource = isPostgres() ? POSTGRES_SCHEMA_RESOURCE : SQLITE_SCHEMA_RESOURCE;
        String schemaSql = loadSchemaSql(resource);
        String[] statements = schemaSql.split(";");

        try (Connection connection = getConnection();
             Statement stmt = connection.createStatement()) {
            for (String rawStatement : statements) {
                String sql = rawStatement.trim();
                if (!sql.isEmpty()) {
                    stmt.execute(sql);
                }
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to initialize " + engine.getLabel()
                    + " database schema: " + ex.getMessage(), ex);
        }
    }

    private String loadSchemaSql(String resource) {
        try (InputStream inputStream = DatabaseManager.class.getResourceAsStream(resource)) {
            if (inputStream == null) {
                throw new LibraryException("Database schema resource not found: " + resource);
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
                return reader.lines()
                        .filter(line -> !line.trim().startsWith("--"))
                        .collect(Collectors.joining("\n"));
            }
        } catch (IOException ex) {
            throw new LibraryException("Could not read database schema script.", ex);
        }
    }
}
