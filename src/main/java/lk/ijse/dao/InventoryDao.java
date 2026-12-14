package lk.ijse.dao;

import lk.ijse.db.Database;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** SQL used by the inventory screen. Stock changes and their audit rows share a transaction. */
public class InventoryDao {
    public List<MasterRecord> searchProducts(String text, boolean lowStockOnly) throws SQLException {
        String sql = "SELECT p.product_id, p.product_code, p.product_name, c.category_name, "
                + "p.stock_quantity, p.low_stock_threshold, p.is_active "
                + "FROM product p JOIN category c ON c.category_id=p.category_id "
                + "WHERE (?='' OR p.product_code LIKE ? OR p.product_name LIKE ? OR c.category_name LIKE ?) "
                + "AND (?=FALSE OR (p.is_active=TRUE AND p.stock_quantity<=p.low_stock_threshold)) "
                + "ORDER BY p.product_name";
        List<MasterRecord> records = new ArrayList<>();
        String query = text == null ? "" : text.trim();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, query);
            statement.setString(2, "%" + query + "%");
            statement.setString(3, "%" + query + "%");
            statement.setString(4, "%" + query + "%");
            statement.setBoolean(5, lowStockOnly);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    Map<String, String> values = new LinkedHashMap<>();
                    values.put("product_code", results.getString("product_code"));
                    values.put("product_name", results.getString("product_name"));
                    values.put("category_name", results.getString("category_name"));
                    values.put("stock_quantity", String.valueOf(results.getInt("stock_quantity")));
                    values.put("low_stock_threshold", String.valueOf(results.getInt("low_stock_threshold")));
                    values.put("status", results.getBoolean("is_active") ? "ACTIVE" : "INACTIVE");
                    records.add(new MasterRecord(results.getInt("product_id"), values));
                }
            }
        }
        return records;
    }

    public List<MasterDataStat> getStats() throws SQLException {
        String sql = "SELECT COUNT(*) AS `Active products`, "
                + "COALESCE(SUM(stock_quantity<=low_stock_threshold),0) AS `Low stock`, "
                + "COALESCE(SUM(stock_quantity=0),0) AS `Out of stock` "
                + "FROM product WHERE is_active=TRUE";
        List<MasterDataStat> stats = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            if (results.next()) {
                stats.add(new MasterDataStat("Active products", String.valueOf(results.getInt(1))));
                stats.add(new MasterDataStat("Low stock", String.valueOf(results.getInt(2))));
                stats.add(new MasterDataStat("Out of stock", String.valueOf(results.getInt(3))));
            }
        }
        return stats;
    }

    public void setStockQuantity(int productId, int newQuantity, int changedBy, String note)
            throws SQLException {
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int oldQuantity;
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT stock_quantity, is_active FROM product WHERE product_id=? FOR UPDATE")) {
                    statement.setInt(1, productId);
                    try (ResultSet results = statement.executeQuery()) {
                        if (!results.next()) throw new SQLException("Product was not found.");
                        if (!results.getBoolean("is_active")) {
                            throw new SQLException("Inactive products cannot be adjusted.", "45000");
                        }
                        oldQuantity = results.getInt("stock_quantity");
                    }
                }

                int change = newQuantity - oldQuantity;
                if (change == 0) throw new SQLException("Stock quantity has not changed.", "45000");

                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE product SET stock_quantity=? WHERE product_id=?")) {
                    statement.setInt(1, newQuantity);
                    statement.setInt(2, productId);
                    statement.executeUpdate();
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO inventory_movement "
                                + "(product_id, movement_type, quantity_change, changed_by, note) "
                                + "VALUES (?, 'ADJUSTMENT', ?, ?, ?)")) {
                    statement.setInt(1, productId);
                    statement.setInt(2, change);
                    statement.setInt(3, changedBy);
                    statement.setString(4, note);
                    statement.executeUpdate();
                }
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }
}
