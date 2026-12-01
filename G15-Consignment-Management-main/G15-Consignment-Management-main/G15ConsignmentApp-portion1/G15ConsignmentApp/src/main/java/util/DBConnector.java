
package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnector {

    private static final String URL =
            "jdbc:mysql://localhost:3306/G15_consign";

    private static final String USER = "root";

    // Gets your MySQL password from your computer's environment variable
    private static final String PASSWORD =
            System.getenv("MYSQL_PASSWORD");

    public static Connection getConnection() throws SQLException {

        if (PASSWORD == null || PASSWORD.isEmpty()) {
            throw new SQLException(
                    "MYSQL_PASSWORD environment variable is not set."
            );
        }

        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
