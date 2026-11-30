package com.thekkekkara.insiders.identity.bootstrap;

import java.io.Console;
import java.nio.CharBuffer;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** Deliberate one-shot operator command. Never starts the web server. */
public final class InitialPlatformAdminBootstrap {
    private InitialPlatformAdminBootstrap() { }

    public static int run() {
        Console console = System.console();
        if (console == null || !console.isTerminal()) {
            System.err.println("Bootstrap requires an interactive terminal for hidden password input.");
            return 1;
        }

        char[] password = null;
        char[] confirmation = null;
        String stage = "configuration";
        try {
            BootstrapDatabaseConfig database = BootstrapDatabaseConfig.fromEnvironment(System.getenv());
            console.printf("Target: %s%n", database.targetDescription());
            String confirmedDatabase = console.readLine("Type the database name to confirm: ");
            if (!database.databaseName().equals(confirmedDatabase)) {
                console.printf("Bootstrap cancelled.%n");
                return 1;
            }

            stage = "migration validation";
            database.validateMigrations();

            stage = "administrator input";
            BootstrapAdminDetails details = new BootstrapAdminDetails(
                    console.readLine("Administrator username: "),
                    console.readLine("Administrator email: "),
                    console.readLine("First name: "),
                    console.readLine("Last name: "));
            details.validate();

            password = console.readPassword("Administrator password (minimum 15 characters): ");
            confirmation = console.readPassword("Confirm password: ");
            BootstrapAdminDetails.validatePassword(password, confirmation);
            String passwordHash = new BCryptPasswordEncoder(12).encode(CharBuffer.wrap(password));
            stage = "administrator provisioning";
            try (Connection connection = database.connect()) {
                boolean created = new InitialPlatformAdminProvisioner().createFirstAdmin(connection, details, passwordHash);
                if (!created) {
                    console.printf("Bootstrap refused: the database already contains users or bootstrap was completed.%n");
                    return 1;
                }
            }

            console.printf("Initial platform administrator created successfully.%n");
            return 0;
        } catch (IllegalArgumentException exception) {
            console.printf("Bootstrap refused: invalid configuration or administrator input.%n");
            return 1;
        } catch (Exception exception) {
            // Do not print SQL exceptions, driver configuration, credentials or password hashes.
            console.printf("Bootstrap failed. Verify database connectivity, migration validation and operator permissions.%n");
            console.printf("Diagnostic: stage=%s, category=%s%n", stage, exception.getClass().getSimpleName());
            Throwable cause = exception.getCause();
            if (cause != null) console.printf("Cause category: %s%n", cause.getClass().getSimpleName());
            for (Throwable failure = exception; failure != null; failure = failure.getCause()) {
                if (failure instanceof SQLException sqlFailure) {
                    String state = sqlFailure.getSQLState();
                    if (state != null && state.matches("[A-Z0-9]{5}")) {
                        console.printf("SQLSTATE: %s%n", state);
                    }
                    break;
                }
            }
            return 1;
        } finally {
            if (password != null) Arrays.fill(password, '\0');
            if (confirmation != null) Arrays.fill(confirmation, '\0');
        }
    }
}
