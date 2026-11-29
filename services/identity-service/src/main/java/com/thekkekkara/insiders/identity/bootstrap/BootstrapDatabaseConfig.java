package com.thekkekkara.insiders.identity.bootstrap;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;

import org.flywaydb.core.Flyway;

/** Explicit operator-only configuration; never include credentials in diagnostics. */
final class BootstrapDatabaseConfig {
    private final String databaseName;
    private final String host;
    private final int port;
    private final String username;
    private final String password;

    private BootstrapDatabaseConfig(String databaseName, String host, int port, String username, String password) {
        this.databaseName = databaseName;
        this.host = host;
        this.port = port;
        this.username = username;
        this.password = password;
    }

    static BootstrapDatabaseConfig fromEnvironment(Map<String, String> environment) {
        if (!"prod".equals(environment.get("SPRING_PROFILES_ACTIVE"))) {
            throw new IllegalArgumentException("Bootstrap requires the explicit prod profile.");
        }
        if (!"auth".equals(environment.get("IDENTITY_DB_SCHEMA"))) {
            throw new IllegalArgumentException("Bootstrap requires the auth schema.");
        }

        String host = required(environment, "IDENTITY_DB_HOST");
        String database = required(environment, "IDENTITY_DB_NAME");
        if (!host.matches("[A-Za-z0-9.-]+") || !database.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("Invalid database host or name.");
        }

        int port;
        try {
            port = Integer.parseInt(required(environment, "IDENTITY_DB_PORT"));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid database port.");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Invalid database port.");
        }

        return new BootstrapDatabaseConfig(database, host, port,
                required(environment, "IDENTITY_DB_USER"), required(environment, "IDENTITY_DB_PASSWORD"));
    }

    String databaseName() { return databaseName; }

    String targetDescription() { return host + ":" + port + "/" + databaseName + " (auth schema)"; }

    String jdbcUrl() {
        // Only loopback may use a local unencrypted connection. Remote PostgreSQL requires verified TLS.
        String sslMode = "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host)
                ? "disable" : "verify-full";
        return "jdbc:postgresql://" + host + ":" + port + "/" + databaseName
                + "?currentSchema=auth&sslmode=" + sslMode + "&connectTimeout=5&socketTimeout=15";
    }

    void validateMigrations() {
        Flyway flyway = Flyway.configure()
                .dataSource(jdbcUrl(), username, password)
                .defaultSchema("auth")
                .schemas("auth")
                .locations("classpath:db/migrations")
                .cleanDisabled(true)
                .ignoreMigrationPatterns(new String[0])
                .load();
        flyway.validate();
        if (flyway.info().pending().length != 0) {
            throw new IllegalStateException("Required schema migrations are pending.");
        }
    }

    Connection connect() throws SQLException {
        return DriverManager.getConnection(jdbcUrl(), username, password);
    }

    private static String required(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Required database configuration is missing: " + name);
        }
        return value;
    }
}
