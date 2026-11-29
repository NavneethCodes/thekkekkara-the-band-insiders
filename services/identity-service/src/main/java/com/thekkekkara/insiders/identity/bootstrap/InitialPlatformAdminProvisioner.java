package com.thekkekkara.insiders.identity.bootstrap;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** No Spring bean or public API: invoked only by the local bootstrap command. */
final class InitialPlatformAdminProvisioner {

    boolean createFirstAdmin(Connection connection, BootstrapAdminDetails details, String passwordHash)
            throws SQLException {
        if (!connection.getAutoCommit()) {
            throw new IllegalStateException("Bootstrap requires a dedicated database connection.");
        }
        // The emptiness query must see changes committed by a preceding lock holder.
        connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        connection.setAutoCommit(false);
        try {
            try (Statement statement = connection.createStatement()) {
                statement.setQueryTimeout(10);
                statement.execute("SET LOCAL lock_timeout = '5s'");
                // Serialize first-user creation, including competing INSERT/DELETE operations.
                statement.execute("LOCK TABLE auth.users, auth.platform_admin_bootstrap IN SHARE ROW EXCLUSIVE MODE");
                try (ResultSet rows = statement.executeQuery("""
                        SELECT EXISTS (SELECT 1 FROM auth.users)
                            OR EXISTS (SELECT 1 FROM auth.platform_admin_bootstrap)
                        """)) {
                    if (!rows.next()) throw new SQLException("Could not verify empty user table.");
                    if (rows.getBoolean(1)) {
                        connection.rollback();
                        return false;
                    }
                }
            }

            String sql = """
                    INSERT INTO auth.users (username, email, password_hash, first_name, last_name,
                                            enabled, account_locked, is_platform_admin)
                    VALUES (?, ?, ?, ?, ?, TRUE, FALSE, TRUE)
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setQueryTimeout(10);
                statement.setString(1, details.username());
                statement.setString(2, details.email());
                statement.setString(3, passwordHash);
                statement.setString(4, details.firstName());
                statement.setString(5, details.lastName());
                if (statement.executeUpdate() != 1) throw new SQLException("Unexpected bootstrap insert result.");
            }
            // Persist completion independently of the user row, in the same transaction.
            try (Statement statement = connection.createStatement()) {
                statement.setQueryTimeout(10);
                if (statement.executeUpdate("INSERT INTO auth.platform_admin_bootstrap (singleton_id) VALUES (1)") != 1) {
                    throw new SQLException("Could not record bootstrap completion.");
                }
            }
            connection.commit();
            return true;
        } catch (SQLException | RuntimeException exception) {
            try { connection.rollback(); } catch (SQLException rollbackFailure) { exception.addSuppressed(rollbackFailure); }
            throw exception;
        }
    }
}
