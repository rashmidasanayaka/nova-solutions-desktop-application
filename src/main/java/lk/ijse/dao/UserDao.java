package lk.ijse.dao;

import lk.ijse.db.Database;
import lk.ijse.model.LoginUser;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Database operations used by the login and first-run setup screens. */
public class UserDao {
    private static final String[][] DEFAULT_ROLES = {
            {"Manager", "Manages the shop and all system sections"},
            {"Sales Employee", "Manages customers and sales"},
            {"Inventory Assistant", "Manages products, purchases, and stock"},
            {"Repair Technician", "Manages assigned repair work"},
            {"Cashier", "Manages payments and sales transactions"},
            {"System Operator", "Manages system operation tasks"}
    };

    public void ensureDefaultRoles() throws SQLException {
        String sql = "INSERT IGNORE INTO role (role_name, description) VALUES (?, ?)";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (String[] role : DEFAULT_ROLES) {
                statement.setString(1, role[0]);
                statement.setString(2, role[1]);
                statement.executeUpdate();
            }
        }
    }

    public int countAccounts() throws SQLException {
        String sql = "SELECT COUNT(*) FROM user_account";
        try (Connection connection = Database.getConnection();
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery(sql)) {
            results.next();
            return results.getInt(1);
        }
    }

    public void registerAccount(String name, String nic, String jobTitle,
                                String roleName, String username,
                                String passwordHash) throws SQLException {
        String employeeSql =
                "INSERT INTO employee (name, nic, job_title) VALUES (?, ?, ?)";
        String roleSql = "SELECT role_id FROM role WHERE role_name = ?";
        String accountSql = "INSERT INTO user_account "
                + "(employee_id, role_id, username, password_hash) VALUES (?, ?, ?, ?)";

        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int employeeId;
                try (PreparedStatement employeeStatement = connection.prepareStatement(
                        employeeSql, Statement.RETURN_GENERATED_KEYS)) {
                    employeeStatement.setString(1, name);
                    employeeStatement.setString(2, nic);
                    employeeStatement.setString(3, jobTitle);
                    employeeStatement.executeUpdate();
                    try (ResultSet keys = employeeStatement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("The employee record could not be created.");
                        }
                        employeeId = keys.getInt(1);
                    }
                }

                int roleId;
                try (PreparedStatement roleStatement = connection.prepareStatement(roleSql)) {
                    roleStatement.setString(1, roleName);
                    try (ResultSet results = roleStatement.executeQuery()) {
                        if (!results.next()) {
                            throw new SQLException("The selected role is missing.");
                        }
                        roleId = results.getInt("role_id");
                    }
                }

                try (PreparedStatement accountStatement = connection.prepareStatement(accountSql)) {
                    accountStatement.setInt(1, employeeId);
                    accountStatement.setInt(2, roleId);
                    accountStatement.setString(3, username);
                    accountStatement.setString(4, passwordHash);
                    accountStatement.executeUpdate();
                }

                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    public void createFirstManager(String name, String nic, String username,
                                   String passwordHash) throws SQLException {
        String employeeSql =
                "INSERT INTO employee (name, nic, job_title) VALUES (?, ?, 'Manager')";
        String roleSql = "SELECT role_id FROM role WHERE role_name = 'Manager'";
        String accountSql = "INSERT INTO user_account "
                + "(employee_id, role_id, username, password_hash) VALUES (?, ?, ?, ?)";

        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                if (countAccounts(connection) > 0) {
                    throw new SQLException("A manager account has already been created.");
                }

                int employeeId;
                try (PreparedStatement employeeStatement = connection.prepareStatement(
                        employeeSql, Statement.RETURN_GENERATED_KEYS)) {
                    employeeStatement.setString(1, name);
                    employeeStatement.setString(2, nic);
                    employeeStatement.executeUpdate();
                    try (ResultSet keys = employeeStatement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("The employee record could not be created.");
                        }
                        employeeId = keys.getInt(1);
                    }
                }

                int managerRoleId;
                try (PreparedStatement roleStatement = connection.prepareStatement(roleSql);
                     ResultSet results = roleStatement.executeQuery()) {
                    if (!results.next()) {
                        throw new SQLException("The Manager role is missing.");
                    }
                    managerRoleId = results.getInt("role_id");
                }

                try (PreparedStatement accountStatement = connection.prepareStatement(accountSql)) {
                    accountStatement.setInt(1, employeeId);
                    accountStatement.setInt(2, managerRoleId);
                    accountStatement.setString(3, username);
                    accountStatement.setString(4, passwordHash);
                    accountStatement.executeUpdate();
                }

                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    public LoginUser findByUsername(String username) throws SQLException {
        String sql = "SELECT e.employee_id, e.name, e.status, ua.username, ua.is_active, ua.password_hash, r.role_name "
                + "FROM user_account ua "
                + "JOIN employee e ON e.employee_id = ua.employee_id "
                + "JOIN role r ON r.role_id = ua.role_id "
                + "WHERE ua.username = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return null;
                }

                return new LoginUser(
                        results.getInt("employee_id"),
                        results.getString("name"),
                        results.getString("username"),
                        results.getString("role_name"),
                        results.getBoolean("is_active"),
                        "ACTIVE".equals(results.getString("status")),
                        results.getString("password_hash"));
            }
        }
    }

    public void updatePassword(int employeeId, String passwordHash) throws SQLException {
        String sql = "UPDATE user_account SET password_hash=? WHERE employee_id=?";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, passwordHash);
            statement.setInt(2, employeeId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("The signed-in account could not be found.");
            }
        }
    }

    private int countAccounts(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery("SELECT COUNT(*) FROM user_account")) {
            results.next();
            return results.getInt(1);
        }
    }
}
