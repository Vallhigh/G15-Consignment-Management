package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DBConnector {
    private static final String URL = setting("g15.db.url", "G15_DB_URL",
            "jdbc:mysql://localhost:3306/G15_consign_v2");
    private static final String USER = setting("g15.db.user", "G15_DB_USER", "root");
    private static final String PASSWORD = setting("g15.db.password", "G15_DB_PASSWORD", "");

    private DBConnector() { }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    private static String setting(String property, String environment, String fallback) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) {
            value = System.getenv(environment);
        }
        return value == null || value.isBlank() ? fallback : value;
    }
}
