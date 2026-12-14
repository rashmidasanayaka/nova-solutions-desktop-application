package lk.ijse.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class Database {
    private static final Database INSTANCE = new Database();
    private static final String URL = "jdbc:mysql://localhost:3306/nova_mobile_solutions";
    private static final String USERNAME = "root";
    private static final String PASSWORD = "1234";

    private Database() {
    }

    public static Database getInstance() {
        return INSTANCE;
    }

    public static Connection getConnection() throws SQLException {
        return INSTANCE.createConnection();
    }

    private Connection createConnection() throws SQLException {
        return DriverManager.getConnection(URL, USERNAME, PASSWORD);
    }
}
