package lk.ijse.dao;

import lk.ijse.db.Database;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.PaymentDraft;
import lk.ijse.model.PaymentTransaction;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Payment queries and balance-safe payment posting. */
public class PaymentDao {
    public List<PaymentTransaction> getUnpaidSales() throws SQLException {
        String sql = "SELECT s.sale_id,COALESCE(i.invoice_number,CONCAT('Sale #',s.sale_id)) AS label, "
                + "COALESCE(c.name,'Walk-in customer') AS customer_name, "
                + "(SELECT COALESCE(SUM(si.quantity*si.unit_price),0) FROM sale_item si WHERE si.sale_id=s.sale_id) "
                + "- (SELECT COALESCE(SUM(p.amount),0) FROM payment p WHERE p.sale_id=s.sale_id AND p.status='COMPLETED') AS due "
                + "FROM sale s LEFT JOIN invoice i ON i.sale_id=s.sale_id LEFT JOIN customer c ON c.customer_id=s.customer_id "
                + "WHERE s.status='COMPLETED' HAVING due>0 ORDER BY s.sale_date DESC";
        return readTransactions(sql, "SALE");
    }

    public List<PaymentTransaction> getUnpaidRepairs() throws SQLException {
        String sql = "SELECT r.repair_id, r.repair_number AS label,c.name AS customer_name, "
                + "(CASE WHEN r.final_cost>0 THEN r.final_cost ELSE r.estimated_cost END) "
                + "- (SELECT COALESCE(SUM(p.amount),0) FROM payment p WHERE p.repair_id=r.repair_id AND p.status='COMPLETED') AS due "
                + "FROM repair r JOIN customer c ON c.customer_id=r.customer_id "
                + "WHERE r.status<>'CANCELLED' HAVING due>0 ORDER BY r.received_at DESC";
        return readTransactions(sql, "REPAIR");
    }

    private List<PaymentTransaction> readTransactions(String sql, String type) throws SQLException {
        List<PaymentTransaction> transactions = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) transactions.add(new PaymentTransaction(results.getInt(1), type,
                    results.getString("label") + " · " + results.getString("customer_name"),
                    results.getBigDecimal("due")));
        }
        return transactions;
    }

    public List<MasterRecord> search(String text) throws SQLException {
        String sql = "SELECT p.payment_id,COALESCE(p.payment_ref,CONCAT('PAY-',p.payment_id)) AS payment_ref, "
                + "COALESCE(c.name,'Walk-in customer') AS customer_name,p.sale_id,p.repair_id,p.payment_date, "
                + "p.amount,p.method,p.status,COALESCE(i.invoice_number,r.repair_number,'') AS transaction_ref "
                + "FROM payment p LEFT JOIN sale s ON s.sale_id=p.sale_id LEFT JOIN repair r ON r.repair_id=p.repair_id "
                + "LEFT JOIN customer c ON c.customer_id=COALESCE(s.customer_id,r.customer_id) "
                + "LEFT JOIN invoice i ON i.sale_id=p.sale_id "
                + "WHERE (?='' OR p.payment_ref LIKE ? OR c.name LIKE ? OR i.invoice_number LIKE ? "
                + "OR r.repair_number LIKE ? OR p.status LIKE ?) ORDER BY p.payment_date DESC LIMIT 100";
        String query = text == null ? "" : text.trim();
        List<MasterRecord> payments = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, query);
            for (int i = 2; i <= 6; i++) statement.setString(i, "%" + query + "%");
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    String type = results.getObject("sale_id") == null ? "Repair" : "Sale";
                    Map<String,String> values = new LinkedHashMap<>();
                    values.put("payment_ref", results.getString("payment_ref"));
                    values.put("customer_name", results.getString("customer_name"));
                    values.put("transaction_ref", type + " · " + results.getString("transaction_ref"));
                    values.put("payment_date", results.getString("payment_date"));
                    values.put("amount", results.getBigDecimal("amount").toPlainString());
                    values.put("method", results.getString("method"));
                    values.put("status", results.getString("status"));
                    payments.add(new MasterRecord(results.getInt("payment_id"), values));
                }
            }
        }
        return payments;
    }

    public List<MasterDataStat> getStats() throws SQLException {
        String sql = "SELECT COUNT(*) AS `Payments today`,COALESCE(SUM(amount),0) AS `Amount today`, "
                + "COALESCE(SUM(status='PENDING'),0) AS `Pending payments` FROM payment "
                + "WHERE payment_date>=CURDATE() AND payment_date<CURDATE()+INTERVAL 1 DAY";
        List<MasterDataStat> stats = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            if (results.next()) {
                stats.add(new MasterDataStat("Payments today", String.valueOf(results.getInt(1))));
                stats.add(new MasterDataStat("Amount today", results.getBigDecimal(2).toPlainString()));
                stats.add(new MasterDataStat("Pending payments", String.valueOf(results.getInt(3))));
            }
        }
        return stats;
    }

    public void create(PaymentDraft draft, int employeeId) throws SQLException {
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                BigDecimal due = getDue(connection, draft.transactionType, draft.transactionId, true);
                if (due.signum() <= 0 || ("COMPLETED".equals(draft.status) && draft.amount.compareTo(due) > 0)) {
                    throw new SQLException("Payment is greater than the remaining balance.", "45000");
                }
                String sql = "INSERT INTO payment (sale_id,repair_id,payment_ref,amount,method,status,received_by) "
                        + "VALUES (?,?,?,?,?,?,?)";
                int paymentId;
                try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    if ("SALE".equals(draft.transactionType)) {
                        statement.setInt(1, draft.transactionId);
                        statement.setNull(2, java.sql.Types.INTEGER);
                    } else {
                        statement.setNull(1, java.sql.Types.INTEGER);
                        statement.setInt(2, draft.transactionId);
                    }
                    if (draft.reference == null || draft.reference.trim().isEmpty()) statement.setNull(3, java.sql.Types.VARCHAR);
                    else statement.setString(3, draft.reference.trim());
                    statement.setBigDecimal(4, draft.amount);
                    statement.setString(5, draft.method);
                    statement.setString(6, draft.status);
                    statement.setInt(7, employeeId);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Payment could not be created.");
                        paymentId = keys.getInt(1);
                    }
                }
                queuePaymentNotification(connection, paymentId, draft.status);
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    public void updateStatus(int paymentId, String newStatus) throws SQLException {
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                String type;
                int transactionId;
                BigDecimal amount;
                String oldStatus;
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT sale_id,repair_id,amount,status FROM payment WHERE payment_id=? FOR UPDATE")) {
                    statement.setInt(1, paymentId);
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) throw new SQLException("Payment was not found.");
                        type = result.getObject("sale_id") == null ? "REPAIR" : "SALE";
                        transactionId = result.getObject("sale_id") == null
                                ? result.getInt("repair_id") : result.getInt("sale_id");
                        amount = result.getBigDecimal("amount");
                        oldStatus = result.getString("status");
                    }
                }
                if (!("PENDING".equals(oldStatus) && ("COMPLETED".equals(newStatus) || "FAILED".equals(newStatus)))
                        && !("COMPLETED".equals(oldStatus) && "REFUNDED".equals(newStatus))) {
                    throw new SQLException("That payment status change is not allowed.", "45000");
                }
                if ("COMPLETED".equals(newStatus)) {
                    BigDecimal due = getDue(connection, type, transactionId, true);
                    if (amount.compareTo(due) > 0) throw new SQLException("Payment is greater than the remaining balance.", "45000");
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE payment SET status=? WHERE payment_id=?")) {
                    statement.setString(1, newStatus);
                    statement.setInt(2, paymentId);
                    statement.executeUpdate();
                }
                queuePaymentNotification(connection, paymentId, newStatus);
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    private BigDecimal getDue(Connection connection, String type, int id, boolean lock) throws SQLException {
        if ("SALE".equals(type)) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT sale_id FROM sale WHERE sale_id=? AND status='COMPLETED' FOR UPDATE")) {
                statement.setInt(1, id);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) throw new SQLException("Sale was not found or is not completed.", "45000");
                }
            }
            return scalar(connection, "SELECT COALESCE(SUM(quantity*unit_price),0) FROM sale_item WHERE sale_id=?", id)
                    .subtract(scalar(connection, "SELECT COALESCE(SUM(amount),0) FROM payment WHERE sale_id=? AND status='COMPLETED'", id));
        }
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT repair_id FROM repair WHERE repair_id=? AND status<>'CANCELLED' FOR UPDATE")) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Repair was not found or is cancelled.", "45000");
            }
        }
        BigDecimal charge;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT CASE WHEN final_cost>0 THEN final_cost ELSE estimated_cost END FROM repair WHERE repair_id=?")) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) { result.next(); charge = result.getBigDecimal(1); }
        }
        return charge.subtract(scalar(connection,
                "SELECT COALESCE(SUM(amount),0) FROM payment WHERE repair_id=? AND status='COMPLETED'", id));
    }

    private BigDecimal scalar(Connection connection, String sql, int id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) { result.next(); return result.getBigDecimal(1); }
        }
    }

    private void queuePaymentNotification(Connection connection, int paymentId, String status) throws SQLException {
        String subject = "Payment status update";
        String body = "Your payment status is now " + status.toLowerCase() + ".";
        String sql = "INSERT INTO email_notification "
                + "(customer_id,payment_id,notification_type,recipient_email,subject,body) "
                + "SELECT c.customer_id,p.payment_id,'PAYMENT_STATUS',c.email,?,? FROM payment p "
                + "LEFT JOIN sale s ON s.sale_id=p.sale_id LEFT JOIN repair r ON r.repair_id=p.repair_id "
                + "JOIN customer c ON c.customer_id=COALESCE(s.customer_id,r.customer_id) "
                + "WHERE p.payment_id=? AND c.email IS NOT NULL AND TRIM(c.email)<>''";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, subject);
            statement.setString(2, body);
            statement.setInt(3, paymentId);
            statement.executeUpdate();
        }
    }
}
