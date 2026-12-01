package model;

import util.DBConnector;
import java.sql.Connection;
import java.sql.SQLException;

public class MainMenuModel {
    public String checkDatabaseConnection() {
        try (Connection connection = DBConnector.getConnection()) {
            if (connection.isValid(3)) {
                String catalog = connection.getCatalog();
                return "Connected to " + (catalog == null ? "G15_consign_v2" : catalog) + " database.";
            }
            return "Connection could not be validated.";
        } catch (SQLException e) {
            return "Database connection failed: " + e.getMessage();
        }
    }
}
