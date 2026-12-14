package lk.ijse.dao;

import lk.ijse.db.Database;
import lk.ijse.model.LookupOption;
import lk.ijse.model.MasterDataType;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.MasterDataStat;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads and saves the basic shop records using prepared SQL statements. */
public class MasterDataDao {
    public List<MasterRecord> search(MasterDataType type, String text) throws SQLException {
        String sql = searchSql(type);
        String searchText = text == null ? "" : text.trim();
        String pattern = "%" + searchText + "%";
        List<MasterRecord> records = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, searchText);
            for (int i = 2; i <= parameterCount(type); i++) {
                statement.setString(i, pattern);
            }
            try (ResultSet results = statement.executeQuery()) {
                ResultSetMetaData columns = results.getMetaData();
                while (results.next()) {
                    int id = results.getInt("record_id");
                    Map<String, String> values = new LinkedHashMap<>();
                    for (int column = 2; column <= columns.getColumnCount(); column++) {
                        Object value = results.getObject(column);
                        values.put(columns.getColumnLabel(column),
                                value == null ? "" : value.toString());
                    }
                    records.add(new MasterRecord(id, values));
                }
            }
        }
        return records;
    }

    public List<LookupOption> getCategories() throws SQLException {
        String sql = "SELECT category_id, category_name FROM category ORDER BY category_name";
        List<LookupOption> categories = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) {
                categories.add(new LookupOption(
                        results.getInt("category_id"), results.getString("category_name")));
            }
        }
        return categories;
    }

    public List<MasterDataStat> getStats(MasterDataType type) throws SQLException {
        String sql = statsSql(type);
        List<MasterDataStat> stats = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            if (results.next()) {
                ResultSetMetaData columns = results.getMetaData();
                for (int i = 1; i <= columns.getColumnCount(); i++) {
                    stats.add(new MasterDataStat(columns.getColumnLabel(i),
                            String.valueOf(results.getInt(i))));
                }
            }
        }
        return stats;
    }

    public void save(MasterDataType type, Integer id, Map<String, String> values)
            throws SQLException {
        boolean update = id != null;
        String sql = saveSql(type, update);

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            int nextParameter = setValues(statement, type, values);
            if (update) {
                statement.setInt(nextParameter, id);
            }
            statement.executeUpdate();
        }
    }

    /** Removes a record, or marks it inactive when it may be part of business history. */
    public void remove(MasterDataType type, int id) throws SQLException {
        String sql;
        switch (type) {
            case EMPLOYEES:
                sql = "UPDATE employee SET status='INACTIVE' WHERE employee_id=?";
                break;
            case SUPPLIERS:
                sql = "UPDATE supplier SET status='INACTIVE' WHERE supplier_id=?";
                break;
            case PRODUCTS:
                sql = "UPDATE product SET is_active=FALSE WHERE product_id=?";
                break;
            case CUSTOMERS:
                sql = "DELETE FROM customer WHERE customer_id=? "
                        + "AND NOT EXISTS (SELECT 1 FROM sale WHERE sale.customer_id=customer.customer_id) "
                        + "AND NOT EXISTS (SELECT 1 FROM repair WHERE repair.customer_id=customer.customer_id)";
                break;
            case CATEGORIES:
                sql = "DELETE FROM category WHERE category_id=?";
                break;
            default:
                throw new IllegalArgumentException("Unknown records section.");
        }

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            int changedRows = statement.executeUpdate();
            if (type == MasterDataType.CUSTOMERS && changedRows == 0) {
                throw new SQLException("Customer is linked to existing sales or repairs.", "45000");
            }
        }
    }

    private String statsSql(MasterDataType type) {
        switch (type) {
            case EMPLOYEES:
                return "SELECT COUNT(*) AS `Total employees`, "
                        + "COALESCE(SUM(status='ACTIVE'),0) AS `Active employees`, "
                        + "COALESCE(SUM(status='INACTIVE'),0) AS `Inactive employees` FROM employee";
            case CUSTOMERS:
                return "SELECT COUNT(*) AS `Total customers`, "
                        + "COALESCE(SUM(nic IS NOT NULL),0) AS `Customers with NIC`, "
                        + "COALESCE(SUM(email IS NOT NULL),0) AS `Customers with email` FROM customer";
            case SUPPLIERS:
                return "SELECT COUNT(*) AS `Total suppliers`, "
                        + "COALESCE(SUM(status='ACTIVE'),0) AS `Active suppliers`, "
                        + "COALESCE(SUM(status='INACTIVE'),0) AS `Inactive suppliers` FROM supplier";
            case CATEGORIES:
                return "SELECT COUNT(*) AS `Total categories`, "
                        + "(SELECT COUNT(DISTINCT category_id) FROM product) AS `Categories in use`, "
                        + "COUNT(*) - (SELECT COUNT(DISTINCT category_id) FROM product) AS `Empty categories` FROM category";
            case PRODUCTS:
                return "SELECT COUNT(*) AS `Total products`, "
                        + "COALESCE(SUM(is_active=TRUE AND stock_quantity <= low_stock_threshold),0) AS `Low stock`, "
                        + "COALESCE(SUM(is_active=TRUE AND stock_quantity=0),0) AS `Out of stock` FROM product";
            default:
                throw new IllegalArgumentException("Unknown records section.");
        }
    }

    private String searchSql(MasterDataType type) {
        switch (type) {
            case EMPLOYEES:
                return "SELECT employee_id AS record_id, name, nic, contact_number, address, job_title, status "
                        + "FROM employee WHERE (? = '' OR name LIKE ? OR nic LIKE ? OR contact_number LIKE ?) "
                        + "ORDER BY name";
            case CUSTOMERS:
                return "SELECT customer_id AS record_id, name, nic, contact_number, email, address "
                        + "FROM customer WHERE (? = '' OR name LIKE ? OR nic LIKE ? OR contact_number LIKE ? OR email LIKE ?) "
                        + "ORDER BY name";
            case SUPPLIERS:
                return "SELECT supplier_id AS record_id, name, email, contact_number, address, status "
                        + "FROM supplier WHERE (? = '' OR name LIKE ? OR email LIKE ? OR contact_number LIKE ?) "
                        + "ORDER BY name";
            case CATEGORIES:
                return "SELECT category_id AS record_id, category_name "
                        + "FROM category WHERE (? = '' OR category_name LIKE ?) ORDER BY category_name";
            case PRODUCTS:
                return "SELECT p.product_id AS record_id, p.product_code, p.product_name, "
                        + "p.category_id, c.category_name, p.selling_price, p.stock_quantity, p.low_stock_threshold, p.is_active "
                        + "FROM product p JOIN category c ON c.category_id = p.category_id "
                        + "WHERE (? = '' OR p.product_code LIKE ? OR p.product_name LIKE ? OR c.category_name LIKE ?) "
                        + "ORDER BY p.product_name";
            default:
                throw new IllegalArgumentException("Unknown records section.");
        }
    }

    private int parameterCount(MasterDataType type) {
        switch (type) {
            case EMPLOYEES:
                return 4;
            case CUSTOMERS:
                return 5;
            case SUPPLIERS:
            case PRODUCTS:
                return 4;
            case CATEGORIES:
                return 2;
            default:
                throw new IllegalArgumentException("Unknown records section.");
        }
    }

    private String saveSql(MasterDataType type, boolean update) {
        switch (type) {
            case EMPLOYEES:
                return update
                        ? "UPDATE employee SET name=?, nic=?, contact_number=?, address=?, job_title=?, status=? WHERE employee_id=?"
                        : "INSERT INTO employee (name, nic, contact_number, address, job_title, status) VALUES (?, ?, ?, ?, ?, ?)";
            case CUSTOMERS:
                return update
                        ? "UPDATE customer SET name=?, nic=?, contact_number=?, email=?, address=? WHERE customer_id=?"
                        : "INSERT INTO customer (name, nic, contact_number, email, address) VALUES (?, ?, ?, ?, ?)";
            case SUPPLIERS:
                return update
                        ? "UPDATE supplier SET name=?, email=?, contact_number=?, address=?, status=? WHERE supplier_id=?"
                        : "INSERT INTO supplier (name, email, contact_number, address, status) VALUES (?, ?, ?, ?, ?)";
            case CATEGORIES:
                return update
                        ? "UPDATE category SET category_name=? WHERE category_id=?"
                        : "INSERT INTO category (category_name) VALUES (?)";
            case PRODUCTS:
                return update
                        ? "UPDATE product SET product_code=?, product_name=?, category_id=?, selling_price=?, low_stock_threshold=?, is_active=? WHERE product_id=?"
                        : "INSERT INTO product (product_code, product_name, category_id, selling_price, low_stock_threshold, is_active) VALUES (?, ?, ?, ?, ?, ?)";
            default:
                throw new IllegalArgumentException("Unknown records section.");
        }
    }

    private int setValues(PreparedStatement statement, MasterDataType type,
                          Map<String, String> values) throws SQLException {
        switch (type) {
            case EMPLOYEES:
                statement.setString(1, values.get("name"));
                statement.setString(2, values.get("nic"));
                setOptionalText(statement, 3, values.get("contact_number"));
                setOptionalText(statement, 4, values.get("address"));
                statement.setString(5, values.get("job_title"));
                statement.setString(6, values.get("status"));
                return 7;
            case CUSTOMERS:
                statement.setString(1, values.get("name"));
                setOptionalText(statement, 2, values.get("nic"));
                statement.setString(3, values.get("contact_number"));
                setOptionalText(statement, 4, values.get("email"));
                setOptionalText(statement, 5, values.get("address"));
                return 6;
            case SUPPLIERS:
                statement.setString(1, values.get("name"));
                setOptionalText(statement, 2, values.get("email"));
                setOptionalText(statement, 3, values.get("contact_number"));
                setOptionalText(statement, 4, values.get("address"));
                statement.setString(5, values.get("status"));
                return 6;
            case CATEGORIES:
                statement.setString(1, values.get("category_name"));
                return 2;
            case PRODUCTS:
                statement.setString(1, values.get("product_code"));
                statement.setString(2, values.get("product_name"));
                statement.setInt(3, Integer.parseInt(values.get("category_id")));
                statement.setBigDecimal(4, new BigDecimal(values.get("selling_price")));
                statement.setInt(5, Integer.parseInt(values.get("low_stock_threshold")));
                statement.setBoolean(6, Boolean.parseBoolean(values.get("is_active")));
                return 7;
            default:
                throw new IllegalArgumentException("Unknown records section.");
        }
    }

    private void setOptionalText(PreparedStatement statement, int index, String value)
            throws SQLException {
        if (value == null || value.trim().isEmpty()) {
            statement.setNull(index, java.sql.Types.VARCHAR);
        } else {
            statement.setString(index, value.trim());
        }
    }
}
