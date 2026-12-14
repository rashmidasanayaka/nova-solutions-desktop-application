package lk.ijse.dao;

import lk.ijse.db.Database;
import lk.ijse.model.LookupOption;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.SaleLine;
import lk.ijse.model.SaleProduct;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** SQL operations for sales, invoice creation, and stock reduction. */
public class SalesDao {
    public List<LookupOption> getCustomers() throws SQLException {
        List<LookupOption> customers = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT customer_id, name FROM customer ORDER BY name");
             ResultSet results = statement.executeQuery()) {
            while (results.next()) customers.add(new LookupOption(
                    results.getInt("customer_id"), results.getString("name")));
        }
        return customers;
    }

    public List<SaleProduct> getProducts() throws SQLException {
        List<SaleProduct> products = new ArrayList<>();
        String sql = "SELECT product_id, product_code, product_name, stock_quantity, selling_price "
                + "FROM product WHERE is_active=TRUE AND stock_quantity>0 ORDER BY product_name";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) products.add(new SaleProduct(
                    results.getInt("product_id"), results.getString("product_code"),
                    results.getString("product_name"), results.getInt("stock_quantity"),
                    results.getBigDecimal("selling_price")));
        }
        return products;
    }

    public List<MasterRecord> search(String text) throws SQLException {
        String sql = "SELECT s.sale_id, COALESCE(c.name, 'Walk-in customer') AS customer_name, "
                + "s.sale_date, s.status, i.invoice_number, COALESCE(SUM(si.quantity*si.unit_price),0) AS total "
                + "FROM sale s LEFT JOIN customer c ON c.customer_id=s.customer_id "
                + "LEFT JOIN sale_item si ON si.sale_id=s.sale_id "
                + "LEFT JOIN invoice i ON i.sale_id=s.sale_id "
                + "WHERE (?='' OR CAST(s.sale_id AS CHAR) LIKE ? OR c.name LIKE ? OR i.invoice_number LIKE ?) "
                + "GROUP BY s.sale_id, c.name, s.sale_date, s.status, i.invoice_number "
                + "ORDER BY s.sale_date DESC LIMIT 100";
        String query = text == null ? "" : text.trim();
        List<MasterRecord> sales = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, query);
            statement.setString(2, "%" + query + "%");
            statement.setString(3, "%" + query + "%");
            statement.setString(4, "%" + query + "%");
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    Map<String, String> values = new LinkedHashMap<>();
                    values.put("sale_id", String.valueOf(results.getInt("sale_id")));
                    values.put("customer_name", results.getString("customer_name"));
                    values.put("sale_date", results.getString("sale_date"));
                    values.put("status", results.getString("status"));
                    values.put("invoice_number", results.getString("invoice_number"));
                    values.put("total", results.getBigDecimal("total").toPlainString());
                    sales.add(new MasterRecord(results.getInt("sale_id"), values));
                }
            }
        }
        return sales;
    }

    public List<MasterDataStat> getStats() throws SQLException {
        String sql = "SELECT COUNT(DISTINCT s.sale_id) AS `Transactions today`, "
                + "COALESCE(SUM(si.quantity*si.unit_price),0) AS `Sales today`, "
                + "COALESCE(SUM(si.quantity),0) AS `Units sold today` "
                + "FROM sale s LEFT JOIN sale_item si ON si.sale_id=s.sale_id "
                + "WHERE s.status='COMPLETED' AND s.sale_date>=CURDATE() "
                + "AND s.sale_date<CURDATE()+INTERVAL 1 DAY";
        List<MasterDataStat> stats = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            if (results.next()) {
                stats.add(new MasterDataStat("Transactions today", String.valueOf(results.getInt(1))));
                stats.add(new MasterDataStat("Sales today", results.getBigDecimal(2).toPlainString()));
                stats.add(new MasterDataStat("Units sold today", String.valueOf(results.getInt(3))));
            }
        }
        return stats;
    }

    public String completeSale(Integer customerId, int employeeId, String notes, List<SaleLine> lines)
            throws SQLException {
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int saleId;
                String saleSql = "INSERT INTO sale (customer_id, sold_by, status, notes) VALUES (?, ?, 'COMPLETED', ?)";
                try (PreparedStatement statement = connection.prepareStatement(
                        saleSql, Statement.RETURN_GENERATED_KEYS)) {
                    if (customerId == null) statement.setNull(1, java.sql.Types.INTEGER);
                    else statement.setInt(1, customerId);
                    statement.setInt(2, employeeId);
                    statement.setString(3, notes);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Sale could not be created.");
                        saleId = keys.getInt(1);
                    }
                }

                for (SaleLine line : lines) {
                    java.math.BigDecimal price;
                    try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT selling_price, stock_quantity, is_active FROM product WHERE product_id=? FOR UPDATE")) {
                        statement.setInt(1, line.getProductId());
                        try (ResultSet product = statement.executeQuery()) {
                            if (!product.next() || !product.getBoolean("is_active")) {
                                throw new SQLException("A selected product is missing or inactive.", "45000");
                            }
                            if (product.getInt("stock_quantity") < line.getQuantity()) {
                                throw new SQLException("There is not enough stock for " + line.getProductName() + ".", "45000");
                            }
                            price = product.getBigDecimal("selling_price");
                        }
                    }
                    int saleItemId;
                    try (PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO sale_item (sale_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)",
                            Statement.RETURN_GENERATED_KEYS)) {
                        statement.setInt(1, saleId);
                        statement.setInt(2, line.getProductId());
                        statement.setInt(3, line.getQuantity());
                        statement.setBigDecimal(4, price);
                        statement.executeUpdate();
                        try (ResultSet keys = statement.getGeneratedKeys()) {
                            if (!keys.next()) throw new SQLException("Sale item could not be saved.");
                            saleItemId = keys.getInt(1);
                        }
                    }
                    try (PreparedStatement statement = connection.prepareStatement(
                            "UPDATE product SET stock_quantity=stock_quantity-? WHERE product_id=? AND stock_quantity>=?")) {
                        statement.setInt(1, line.getQuantity());
                        statement.setInt(2, line.getProductId());
                        statement.setInt(3, line.getQuantity());
                        if (statement.executeUpdate() != 1) {
                            throw new SQLException("Stock changed while this sale was being recorded.", "45000");
                        }
                    }
                    try (PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO inventory_movement "
                                    + "(product_id, movement_type, quantity_change, sale_item_id, changed_by, note) "
                                    + "VALUES (?, 'SALE', ?, ?, ?, ?)")) {
                        statement.setInt(1, line.getProductId());
                        statement.setInt(2, -line.getQuantity());
                        statement.setInt(3, saleItemId);
                        statement.setInt(4, employeeId);
                        statement.setString(5, "Sale #" + saleId);
                        statement.executeUpdate();
                    }
                }
                String invoiceNumber = String.format("INV-%08d", saleId);
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO invoice (invoice_number, sale_id, status) VALUES (?, ?, 'ISSUED')")) {
                    statement.setString(1, invoiceNumber);
                    statement.setInt(2, saleId);
                    statement.executeUpdate();
                }
                connection.commit();
                return invoiceNumber;
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }
}
