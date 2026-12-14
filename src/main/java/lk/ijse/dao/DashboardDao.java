package lk.ijse.dao;

import lk.ijse.db.Database;
import lk.ijse.model.DashboardData;
import lk.ijse.model.MasterRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Read-only summary queries for the app home screen. */
public class DashboardDao {
    public DashboardData load() throws SQLException {
        Map<String, String> stats = new LinkedHashMap<>();
        String summarySql = "SELECT "
                + "(SELECT COUNT(*) FROM sale WHERE status='COMPLETED' AND sale_date>=CURDATE() AND sale_date<CURDATE()+INTERVAL 1 DAY) AS transactions_today, "
                + "(SELECT COALESCE(SUM(si.quantity*si.unit_price),0) FROM sale s JOIN sale_item si ON si.sale_id=s.sale_id "
                + "WHERE s.status='COMPLETED' AND s.sale_date>=CURDATE() AND s.sale_date<CURDATE()+INTERVAL 1 DAY) AS sales_today, "
                + "(SELECT COUNT(*) FROM repair WHERE status NOT IN ('CANCELLED','HANDED_OVER')) AS pending_repairs, "
                + "(SELECT COUNT(*) FROM product WHERE is_active=TRUE AND stock_quantity<=low_stock_threshold) AS low_stock, "
                + "(SELECT COUNT(*) FROM customer) AS total_customers";
        try (Connection connection = Database.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(summarySql);
                 ResultSet results = statement.executeQuery()) {
                if (results.next()) {
                    stats.put("transactions_today", String.valueOf(results.getInt("transactions_today")));
                    stats.put("sales_today", results.getBigDecimal("sales_today").toPlainString());
                    stats.put("pending_repairs", String.valueOf(results.getInt("pending_repairs")));
                    stats.put("low_stock", String.valueOf(results.getInt("low_stock")));
                    stats.put("total_customers", String.valueOf(results.getInt("total_customers")));
                }
            }
            return new DashboardData(stats,
                    readRows(connection, "SELECT s.sale_id AS sale_id,COALESCE(i.invoice_number,CONCAT('SALE-',s.sale_id)) AS invoice_number, "
                            + "COALESCE(c.name,'Walk-in customer') AS customer_name,s.sale_date, "
                            + "(SELECT COUNT(*) FROM sale_item x WHERE x.sale_id=s.sale_id) AS item_count, "
                            + "(SELECT COALESCE(SUM(x.quantity*x.unit_price),0) FROM sale_item x WHERE x.sale_id=s.sale_id) AS total "
                            + "FROM sale s LEFT JOIN invoice i ON i.sale_id=s.sale_id LEFT JOIN customer c ON c.customer_id=s.customer_id "
                            + "ORDER BY s.sale_date DESC LIMIT 6", "sale_id", "invoice_number", "customer_name", "sale_date", "item_count", "total"),
                    readRows(connection, "SELECT r.repair_id,r.repair_number,c.name AS customer_name,r.device_model,r.status "
                            + "FROM repair r JOIN customer c ON c.customer_id=r.customer_id "
                            + "WHERE r.status NOT IN ('CANCELLED','HANDED_OVER') ORDER BY r.received_at DESC LIMIT 5",
                            "repair_id", "repair_number", "customer_name", "device_model", "status"),
                    readRows(connection, "SELECT p.product_id,p.product_code,p.product_name,c.category_name,p.stock_quantity,p.low_stock_threshold "
                            + "FROM product p JOIN category c ON c.category_id=p.category_id "
                            + "WHERE p.is_active=TRUE AND p.stock_quantity<=p.low_stock_threshold "
                            + "ORDER BY p.stock_quantity ASC LIMIT 5",
                            "product_id", "product_code", "product_name", "category_name", "stock_quantity", "low_stock_threshold"),
                    readRows(connection, "SELECT DATE(s.sale_date) AS sale_day,COALESCE(SUM(si.quantity*si.unit_price),0) AS sales_total "
                                    + "FROM sale s JOIN sale_item si ON si.sale_id=s.sale_id "
                                    + "WHERE s.status='COMPLETED' AND s.sale_date>=CURDATE()-INTERVAL 6 DAY AND s.sale_date<CURDATE()+INTERVAL 1 DAY "
                                    + "GROUP BY DATE(s.sale_date) ORDER BY sale_day", "sale_day", "sales_total"),
                    readRows(connection, "SELECT status,COUNT(*) AS ticket_count FROM repair "
                                    + "WHERE status NOT IN ('CANCELLED','HANDED_OVER') GROUP BY status ORDER BY status",
                            "status", "ticket_count"));
        }
    }

    private List<MasterRecord> readRows(Connection connection, String sql, String... keys) throws SQLException {
        List<MasterRecord> rows = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql); ResultSet results = statement.executeQuery()) {
            int idIndex = 0;
            while (results.next()) {
                Map<String,String> values = new LinkedHashMap<>();
                for (String key : keys) {
                    Object value = results.getObject(key);
                    values.put(key, value == null ? "" : value.toString());
                }
                Object identity = results.getObject(keys[0]);
                int id = identity instanceof Number ? ((Number) identity).intValue() : 0;
                rows.add(new MasterRecord(id == 0 ? ++idIndex : id, values));
            }
        }
        return rows;
    }
}
