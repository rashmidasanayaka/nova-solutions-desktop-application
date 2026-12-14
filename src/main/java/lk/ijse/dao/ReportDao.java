package lk.ijse.dao;

import lk.ijse.db.Database;
import lk.ijse.model.MasterRecord;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Date-filtered report rows used by the reporting screen. */
public class ReportDao {
    public List<MasterRecord> load(String kind, LocalDate from, LocalDate to) throws SQLException {
        String sql = sqlFor(kind);
        List<MasterRecord> rows = new ArrayList<>();
        try (Connection connection = Database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            if (!"INVENTORY".equals(kind)) {
                statement.setTimestamp(1, Timestamp.valueOf(from.atStartOfDay()));
                statement.setTimestamp(2, Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
            }
            try (ResultSet results = statement.executeQuery()) {
                int rowId = 1;
                int columns = results.getMetaData().getColumnCount();
                while (results.next()) {
                    Map<String,String> values = new LinkedHashMap<>();
                    for (int column = 1; column <= columns; column++) {
                        Object value = results.getObject(column);
                        values.put(results.getMetaData().getColumnLabel(column), value == null ? "" : value.toString());
                    }
                    rows.add(new MasterRecord(rowId++, values));
                }
            }
        }
        return rows;
    }

    private String sqlFor(String kind) {
        switch (kind) {
            case "SALES":
                return "SELECT s.sale_id AS sale_number,COALESCE(i.invoice_number,'') AS invoice, "
                        + "COALESCE(c.name,'Walk-in customer') AS customer,s.sale_date AS sold_at, "
                        + "COALESCE(SUM(si.quantity),0) AS units,COALESCE(SUM(si.quantity*si.unit_price),0) AS total "
                        + "FROM sale s LEFT JOIN customer c ON c.customer_id=s.customer_id "
                        + "LEFT JOIN invoice i ON i.sale_id=s.sale_id LEFT JOIN sale_item si ON si.sale_id=s.sale_id "
                        + "WHERE s.sale_date>=? AND s.sale_date<? GROUP BY s.sale_id,c.name,i.invoice_number ORDER BY s.sale_date DESC";
            case "INVENTORY":
                return "SELECT p.product_code AS code,p.product_name AS product,c.category_name AS category, "
                        + "p.stock_quantity AS in_stock,p.low_stock_threshold AS reorder_at, "
                        + "CASE WHEN p.is_active THEN 'Active' ELSE 'Inactive' END AS status "
                        + "FROM product p JOIN category c ON c.category_id=p.category_id ORDER BY p.product_name";
            case "PURCHASES":
                return "SELECT p.purchase_id AS purchase_number,s.name AS supplier,p.purchase_date AS received_at, "
                        + "COUNT(i.purchase_item_id) AS item_lines,COALESCE(SUM(i.quantity),0) AS units, "
                        + "COALESCE(SUM(i.quantity*i.unit_cost),0) AS total_cost "
                        + "FROM supplier_purchase p JOIN supplier s ON s.supplier_id=p.supplier_id "
                        + "LEFT JOIN supplier_purchase_item i ON i.purchase_id=p.purchase_id "
                        + "WHERE p.purchase_date>=? AND p.purchase_date<? "
                        + "GROUP BY p.purchase_id,s.name,p.purchase_date ORDER BY p.purchase_date DESC";
            case "REPAIRS":
                return "SELECT r.repair_number AS ticket,c.name AS customer,r.device_model AS device, "
                        + "e.name AS technician,r.status,r.received_at "
                        + "FROM repair r JOIN customer c ON c.customer_id=r.customer_id "
                        + "JOIN employee e ON e.employee_id=r.technician_id WHERE r.received_at>=? AND r.received_at<? "
                        + "ORDER BY r.received_at DESC";
            case "PAYMENTS":
                return "SELECT COALESCE(p.payment_ref,CONCAT('PAY-',p.payment_id)) AS reference, "
                        + "COALESCE(i.invoice_number,r.repair_number,'') AS transaction_ref, "
                        + "COALESCE(c.name,'Walk-in customer') AS customer,p.amount,p.method,p.status,p.payment_date "
                        + "FROM payment p LEFT JOIN sale s ON s.sale_id=p.sale_id LEFT JOIN repair r ON r.repair_id=p.repair_id "
                        + "LEFT JOIN invoice i ON i.sale_id=p.sale_id LEFT JOIN customer c ON c.customer_id=COALESCE(s.customer_id,r.customer_id) "
                        + "WHERE p.payment_date>=? AND p.payment_date<? ORDER BY p.payment_date DESC";
            default: throw new IllegalArgumentException("Choose a report type.");
        }
    }
}
