import java.sql.DriverManager;
import java.sql.SQLException;

/** Read-only diagnostic for the dedicated localhost live Identity database. */
class LiveDatabaseConnectionCheck {
    public static void main(String[] args) {
        String url = "jdbc:postgresql://127.0.0.1:55433/insiders_live?currentSchema=auth&connectTimeout=5&socketTimeout=5";
        String password = System.getenv("IDENTITY_DB_PASSWORD");
        try (var connection = DriverManager.getConnection(url, "identity_live_user", password);
                var statement = connection.prepareStatement("SELECT current_user, current_database()");
                var result = statement.executeQuery()) {
            if (!result.next())
                throw new SQLException("No database identity returned");
            System.out.println("Connected: " + result.getString(1) + " / " + result.getString(2));
        } catch (SQLException failure) {
            // Never print connection exception messages, properties or passwords.
            System.err.println("JDBC connection failed. SQLSTATE: " + failure.getSQLState());
            System.exit(1);
        }
    }
}
