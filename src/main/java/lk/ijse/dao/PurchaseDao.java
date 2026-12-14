package lk.ijse.dao;

import lk.ijse.db.Database;
import lk.ijse.model.LookupOption;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.PurchaseLine;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** SQL operations for supplier purchases and their inventory effects. */
public class PurchaseDao {
    public List<LookupOption> getSuppliers() throws SQLException {
        List<LookupOption> suppliers = new ArrayList<>();
        String sql = "SELECT supplier_id, name FROM supplier WHERE status='ACTIVE' ORDER BY name";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) suppliers.add(new LookupOption(
                    results.getInt("supplier_id"), results.getString("name")));
        }
        return suppliers;
    }

    public List<LookupOption> getProducts() throws SQLException {
        List<LookupOption> products = new ArrayList<>();
        String sql = "SELECT product_id, CONCAT(product_code, ' - ', product_name) AS label "
                + "FROM product WHERE is_active=TRUE ORDER BY product_name";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) products.add(new LookupOption(
                    results.getInt("product_id"), results.getString("label")));
        }
        return products;
    }

    public List<MasterRecord> search(String text) throws SQLException {
        String sql = "SELECT p.purchase_id, s.name AS supplier_name, p.purchase_date, p.status, "
                + "COUNT(i.purchase_item_id) AS item_count, COALESCE(SUM(i.quantity*i.unit_cost),0) AS total_cost "
                + "FROM supplier_purchase p JOIN supplier s ON s.supplier_id=p.supplier_id "
                + "LEFT JOIN supplier_purchase_item i ON i.purchase_id=p.purchase_id "
                + "WHERE (?='' OR CAST(p.purchase_id AS CHAR) LIKE ? OR s.name LIKE ?) "
                + "GROUP BY p.purchase_id, s.name, p.purchase_date, p.status ORDER BY p.purchase_date DESC LIMIT 100";
        String query = text == null ? "" : text.trim();
        List<MasterRecord> purchases = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, query);
            statement.setString(2, "%" + query + "%");
            statement.setString(3, "%" + query + "%");
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    Map<String, String> values = new LinkedHashMap<>();
                    values.put("purchase_id", String.valueOf(results.getInt("purchase_id")));
                    values.put("supplier_name", results.getString("supplier_name"));
                    values.put("purchase_date", results.getString("purchase_date"));
                    values.put("item_count", String.valueOf(results.getInt("item_count")));
                    values.put("total_cost", results.getBigDecimal("total_cost").toPlainString());
                    values.put("status", results.getString("status"));
                    purchases.add(new MasterRecord(results.getInt("purchase_id"), values));
                }
            }
        }
        return purchases;
    }

    public List<MasterDataStat> getStats() throws SQLException {
        String sql = "SELECT COUNT(DISTINCT p.purchase_id) AS `Purchases received`, "
                + "COALESCE(SUM(i.quantity),0) AS `Units received`, "
                + "COALESCE(SUM(i.quantity*i.unit_cost),0) AS `Purchase value` "
                + "FROM supplier_purchase p LEFT JOIN supplier_purchase_item i ON i.purchase_id=p.purchase_id "
                + "WHERE p.status='RECEIVED'";
        List<MasterDataStat> stats = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            if (results.next()) {
                stats.add(new MasterDataStat("Purchases received", String.valueOf(results.getInt(1))));
                stats.add(new MasterDataStat("Units received", String.valueOf(results.getInt(2))));
                stats.add(new MasterDataStat("Purchase value", results.getBigDecimal(3).toPlainString()));
            }
        }
        return stats;
    }

    public void receivePurchase(int supplierId, int employeeId, String note, List<PurchaseLine> lines)
            throws SQLException {
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int purchaseId;
                String headerSql = "INSERT INTO supplier_purchase (supplier_id, received_by, status, notes) "
                        + "VALUES (?, ?, 'RECEIVED', ?)";
                try (PreparedStatement statement = connection.prepareStatement(
                        headerSql, Statement.RETURN_GENERATED_KEYS)) {
                    statement.setInt(1, supplierId);
                    statement.setInt(2, employeeId);
                    statement.setString(3, note);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Purchase record could not be created.");
                        purchaseId = keys.getInt(1);
                    }
                }

                for (PurchaseLine line : lines) {
                    try (PreparedStatement productCheck = connection.prepareStatement(
                            "SELECT is_active FROM product WHERE product_id=? FOR UPDATE")) {
                        productCheck.setInt(1, line.getProductId());
                        try (ResultSet product = productCheck.executeQuery()) {
                            if (!product.next() || !product.getBoolean("is_active")) {
                                throw new SQLException("A selected product is missing or inactive.", "45000");
                            }
                        }
                    }
                    int itemId;
                    try (PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO supplier_purchase_item (purchase_id, product_id, quantity, unit_cost) "
                                    + "VALUES (?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                        statement.setInt(1, purchaseId);
                        statement.setInt(2, line.getProductId());
                        statement.setInt(3, line.getQuantity());
                        statement.setBigDecimal(4, line.getUnitCost());
                        statement.executeUpdate();
                        try (ResultSet keys = statement.getGeneratedKeys()) {
                            if (!keys.next()) throw new SQLException("Purchase item could not be saved.");
                            itemId = keys.getInt(1);
                        }
                    }
                    try (PreparedStatement statement = connection.prepareStatement(
                            "UPDATE product SET stock_quantity=stock_quantity+? WHERE product_id=?")) {
                        statement.setInt(1, line.getQuantity());
                        statement.setInt(2, line.getProductId());
                        statement.executeUpdate();
                    }
                    try (PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO inventory_movement "
                                    + "(product_id, movement_type, quantity_change, purchase_item_id, changed_by, note) "
                                    + "VALUES (?, 'PURCHASE', ?, ?, ?, ?)")) {
                        statement.setInt(1, line.getProductId());
                        statement.setInt(2, line.getQuantity());
                        statement.setInt(3, itemId);
                        statement.setInt(4, employeeId);
                        statement.setString(5, "Supplier purchase #" + purchaseId);
                        statement.executeUpdate();
                    }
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
