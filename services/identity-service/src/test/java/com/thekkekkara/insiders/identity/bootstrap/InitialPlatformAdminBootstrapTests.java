package com.thekkekkara.insiders.identity.bootstrap;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class InitialPlatformAdminBootstrapTests {
    private static final BootstrapAdminDetails DETAILS = new BootstrapAdminDetails(
            "test-operator", "operator@example.test", "Test", "Operator");

    @Test
    void requiresExplicitProductionProfile() {
        Map<String, String> env = environment();
        env.put("SPRING_PROFILES_ACTIVE", "dev");
        assertThrows(IllegalArgumentException.class, () -> BootstrapDatabaseConfig.fromEnvironment(env));
        env.put("SPRING_PROFILES_ACTIVE", "prod,dev");
        assertThrows(IllegalArgumentException.class, () -> BootstrapDatabaseConfig.fromEnvironment(env));
    }

    @Test
    void requiresCurrentIdentitySchema() {
        Map<String, String> env = environment();
        env.put("IDENTITY_DB_SCHEMA", "other");
        assertThrows(IllegalArgumentException.class, () -> BootstrapDatabaseConfig.fromEnvironment(env));
    }

    @Test
    void remoteDatabaseRequiresVerifiedTls() {
        Map<String, String> env = environment();
        env.put("IDENTITY_DB_HOST", "db.example.test");
        assertTrue(BootstrapDatabaseConfig.fromEnvironment(env).jdbcUrl().contains("sslmode=verify-full"));
        env.put("IDENTITY_DB_HOST", "localhost");
        assertTrue(BootstrapDatabaseConfig.fromEnvironment(env).jdbcUrl().contains("sslmode=disable"));
    }

    @Test
    void validatesAdministratorProfile() {
        assertDoesNotThrow(DETAILS::validate);
        assertThrows(IllegalArgumentException.class,
                new BootstrapAdminDetails("test-operator", "invalid-email", "Test", "Operator")::validate);
    }

    @Test
    void validatesPasswordAndConfirmation() {
        char[] value = "isolated-test-value".toCharArray();
        assertDoesNotThrow(() -> BootstrapAdminDetails.validatePassword(value, value.clone()));
        assertThrows(IllegalArgumentException.class,
                () -> BootstrapAdminDetails.validatePassword(value, "another-test-value".toCharArray()));
        assertThrows(IllegalArgumentException.class,
                () -> BootstrapAdminDetails.validatePassword("short".toCharArray(), "short".toCharArray()));
        char[] longUtf8 = "é".repeat(37).toCharArray();
        assertThrows(IllegalArgumentException.class, () -> BootstrapAdminDetails.validatePassword(longUtf8, longUtf8));
    }

    @Test
    void emptyUserTableCreatesExactlyOneAdministratorTransactionally() throws SQLException {
        JdbcStub jdbc = new JdbcStub(false, 1);
        assertTrue(new InitialPlatformAdminProvisioner().createFirstAdmin(jdbc.connection(), DETAILS, "test-hash"));
        assertEquals(List.of("isolation", "transaction", "timeout", "lock", "check", "insert", "marker", "commit"), jdbc.events);
        assertEquals(DETAILS.username(), jdbc.parameters.get(1));
        assertEquals("test-hash", jdbc.parameters.get(3));
        assertTrue(jdbc.insertSql.contains("is_platform_admin"));
        assertTrue(jdbc.insertSql.contains("TRUE, FALSE, TRUE"));
    }

    @Test
    void nonemptyUserTableRefusesProvisioningWithoutInsert() throws SQLException {
        JdbcStub jdbc = new JdbcStub(true, 1);
        assertFalse(new InitialPlatformAdminProvisioner().createFirstAdmin(jdbc.connection(), DETAILS, "test-hash"));
        assertEquals(List.of("isolation", "transaction", "timeout", "lock", "check", "rollback"), jdbc.events);
    }

    @Test
    void completionMarkerPreventsAnotherBootstrapEvenWhenUsersAreAbsent() throws SQLException {
        JdbcStub jdbc = new JdbcStub(false, 1);
        jdbc.provisioned = true;
        assertFalse(new InitialPlatformAdminProvisioner().createFirstAdmin(jdbc.connection(), DETAILS, "test-hash"));
        assertEquals(List.of("isolation", "transaction", "timeout", "lock", "check", "rollback"), jdbc.events);
    }

    @Test
    void markerFailureRollsBackAdministratorInsert() {
        JdbcStub jdbc = new JdbcStub(false, 1);
        jdbc.markerRows = 0;
        assertThrows(SQLException.class,
                () -> new InitialPlatformAdminProvisioner().createFirstAdmin(jdbc.connection(), DETAILS, "test-hash"));
        assertEquals("rollback", jdbc.events.getLast());
        assertFalse(jdbc.events.contains("commit"));
    }

    @Test
    void unsuccessfulInsertRollsBack() {
        JdbcStub jdbc = new JdbcStub(false, 0);
        assertThrows(SQLException.class,
                () -> new InitialPlatformAdminProvisioner().createFirstAdmin(jdbc.connection(), DETAILS, "test-hash"));
        assertEquals("rollback", jdbc.events.getLast());
        assertFalse(jdbc.events.contains("commit"));
    }

    private Map<String, String> environment() {
        return new HashMap<>(Map.of(
                "SPRING_PROFILES_ACTIVE", "prod", "IDENTITY_DB_SCHEMA", "auth",
                "IDENTITY_DB_HOST", "localhost", "IDENTITY_DB_PORT", "5432",
                "IDENTITY_DB_NAME", "test_db", "IDENTITY_DB_USER", "test_user",
                "IDENTITY_DB_PASSWORD", "isolated-test-value"));
    }

    /** Models only the JDBC calls used by the new provisioner; never opens a real database. */
    private static final class JdbcStub {
        private final boolean hasUsers;
        private final int insertedRows;
        private boolean provisioned;
        private int markerRows = 1;
        private final List<String> events = new ArrayList<>();
        private final Map<Integer, String> parameters = new HashMap<>();
        private String insertSql;

        JdbcStub(boolean hasUsers, int insertedRows) {
            this.hasUsers = hasUsers;
            this.insertedRows = insertedRows;
        }

        Connection connection() {
            return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[] { Connection.class },
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getAutoCommit" -> true;
                        case "setTransactionIsolation" -> {
                            assertEquals(Connection.TRANSACTION_READ_COMMITTED, args[0]);
                            events.add("isolation"); yield null;
                        }
                        case "setAutoCommit" -> { assertEquals(false, args[0]); events.add("transaction"); yield null; }
                        case "createStatement" -> statement();
                        case "prepareStatement" -> { insertSql = (String) args[0]; yield preparedStatement(); }
                        case "commit" -> { events.add("commit"); yield null; }
                        case "rollback" -> { events.add("rollback"); yield null; }
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        private Statement statement() {
            return (Statement) Proxy.newProxyInstance(Statement.class.getClassLoader(), new Class<?>[] { Statement.class },
                    (proxy, method, args) -> switch (method.getName()) {
                        case "execute" -> {
                            String sql = (String) args[0];
                            if (sql.startsWith("SET LOCAL")) events.add("timeout");
                            else if (sql.startsWith("LOCK TABLE auth.users")) events.add("lock");
                            else throw new UnsupportedOperationException(sql);
                            yield false;
                        }
                        case "executeQuery" -> {
                            assertTrue(((String) args[0]).contains("auth.platform_admin_bootstrap"));
                            events.add("check"); yield resultSet();
                        }
                        case "executeUpdate" -> {
                            assertTrue(((String) args[0]).contains("auth.platform_admin_bootstrap"));
                            events.add("marker"); yield markerRows;
                        }
                        case "setQueryTimeout", "close" -> null;
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        private ResultSet resultSet() {
            return (ResultSet) Proxy.newProxyInstance(ResultSet.class.getClassLoader(), new Class<?>[] { ResultSet.class },
                    (proxy, method, args) -> switch (method.getName()) {
                        case "next" -> true;
                        case "getBoolean" -> hasUsers || provisioned;
                        case "close" -> null;
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        private PreparedStatement preparedStatement() {
            return (PreparedStatement) Proxy.newProxyInstance(PreparedStatement.class.getClassLoader(),
                    new Class<?>[] { PreparedStatement.class }, (proxy, method, args) -> switch (method.getName()) {
                        case "setString" -> { parameters.put((Integer) args[0], (String) args[1]); yield null; }
                        case "executeUpdate" -> { events.add("insert"); yield insertedRows; }
                        case "setQueryTimeout", "close" -> null;
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }
    }
}
