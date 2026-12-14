package lk.ijse.dao;

import lk.ijse.db.Database;
import lk.ijse.model.LookupOption;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.RepairDraft;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** SQL operations for repair tickets and status history. */
public class RepairDao {
    public List<LookupOption> getCustomers() throws SQLException {
        List<LookupOption> customers = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT customer_id,name FROM customer ORDER BY name");
             ResultSet results = statement.executeQuery()) {
            while (results.next()) customers.add(new LookupOption(results.getInt(1), results.getString(2)));
        }
        return customers;
    }

    public List<LookupOption> getTechnicians() throws SQLException {
        List<LookupOption> technicians = new ArrayList<>();
        String sql = "SELECT employee_id,name FROM employee WHERE status='ACTIVE' "
                + "AND job_title LIKE '%Repair%' ORDER BY name";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) technicians.add(new LookupOption(results.getInt(1), results.getString(2)));
        }
        return technicians;
    }

    public List<MasterRecord> search(String text) throws SQLException {
        String sql = "SELECT r.repair_id,r.repair_number,c.name AS customer_name,r.device_model, "
                + "r.reported_problem,e.name AS technician_name,r.status,r.received_at, "
                + "r.estimated_cost,r.final_cost FROM repair r "
                + "JOIN customer c ON c.customer_id=r.customer_id "
                + "JOIN employee e ON e.employee_id=r.technician_id "
                + "WHERE (?='' OR r.repair_number LIKE ? OR c.name LIKE ? OR r.device_model LIKE ? OR r.status LIKE ?) "
                + "ORDER BY r.received_at DESC LIMIT 100";
        String query = text == null ? "" : text.trim();
        List<MasterRecord> repairs = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, query);
            for (int i = 2; i <= 5; i++) statement.setString(i, "%" + query + "%");
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    Map<String,String> values = new LinkedHashMap<>();
                    values.put("repair_number", results.getString("repair_number"));
                    values.put("customer_name", results.getString("customer_name"));
                    values.put("device_model", results.getString("device_model"));
                    values.put("reported_problem", results.getString("reported_problem"));
                    values.put("technician_name", results.getString("technician_name"));
                    values.put("status", results.getString("status"));
                    values.put("received_at", results.getString("received_at"));
                    values.put("estimated_cost", results.getBigDecimal("estimated_cost").toPlainString());
                    values.put("final_cost", results.getBigDecimal("final_cost").toPlainString());
                    repairs.add(new MasterRecord(results.getInt("repair_id"), values));
                }
            }
        }
        return repairs;
    }

    public List<MasterDataStat> getStats() throws SQLException {
        String sql = "SELECT COUNT(*) AS `Open repairs`, "
                + "COALESCE(SUM(status IN ('RECEIVED','DIAGNOSING','WAITING_FOR_PARTS','IN_PROGRESS')),0) AS `In progress`, "
                + "COALESCE(SUM(status='COMPLETED'),0) AS `Completed` FROM repair WHERE status<>'CANCELLED'";
        List<MasterDataStat> stats = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            if (results.next()) {
                stats.add(new MasterDataStat("Open repairs", String.valueOf(results.getInt(1))));
                stats.add(new MasterDataStat("In progress", String.valueOf(results.getInt(2))));
                stats.add(new MasterDataStat("Completed", String.valueOf(results.getInt(3))));
            }
        }
        return stats;
    }

    public String create(RepairDraft draft, int receivedBy) throws SQLException {
        String number = "REP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                String sql = "INSERT INTO repair (repair_number,customer_id,technician_id,received_by,device_type, "
                        + "device_model,imei_or_serial,device_condition,reported_problem,estimated_cost,final_cost,status) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,0,'RECEIVED')";
                int repairId;
                try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, number);
                    statement.setInt(2, draft.customerId);
                    statement.setInt(3, draft.technicianId);
                    statement.setInt(4, receivedBy);
                    statement.setString(5, draft.deviceType);
                    statement.setString(6, draft.deviceModel);
                    statement.setString(7, emptyToNull(draft.serialNumber));
                    statement.setString(8, emptyToNull(draft.deviceCondition));
                    statement.setString(9, draft.reportedProblem);
                    statement.setBigDecimal(10, draft.estimatedCost);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Repair ticket could not be created.");
                        repairId = keys.getInt(1);
                    }
                }
                insertHistory(connection, repairId, "RECEIVED", receivedBy, "Device received");
                queueStatusNotification(connection, repairId, "RECEIVED", "Your device has been received by our repair team.");
                connection.commit();
                return number;
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    public List<String> getHistory(int repairId) throws SQLException {
        List<String> history = new ArrayList<>();
        String sql = "SELECT h.status,h.note,h.changed_at,e.name FROM repair_status_history h "
                + "JOIN employee e ON e.employee_id=h.changed_by WHERE h.repair_id=? ORDER BY h.changed_at DESC";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, repairId);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) history.add(results.getString("changed_at") + " · "
                        + results.getString("status") + " · " + results.getString("name")
                        + (results.getString("note") == null ? "" : " · " + results.getString("note")));
            }
        }
        return history;
    }

    public void changeStatus(int repairId, String oldStatus, String newStatus, int changedBy, String note)
            throws SQLException {
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                String updateSql = "UPDATE repair SET status=?, "
                        + "completed_at=CASE WHEN ?='COMPLETED' THEN CURRENT_TIMESTAMP ELSE completed_at END, "
                        + "handed_over_at=CASE WHEN ?='HANDED_OVER' THEN CURRENT_TIMESTAMP ELSE handed_over_at END "
                        + "WHERE repair_id=? AND status=?";
                try (PreparedStatement statement = connection.prepareStatement(updateSql)) {
                    statement.setString(1, newStatus);
                    statement.setString(2, newStatus);
                    statement.setString(3, newStatus);
                    statement.setInt(4, repairId);
                    statement.setString(5, oldStatus);
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException("Repair status changed. Reload and try again.", "45000");
                    }
                }
                insertHistory(connection, repairId, newStatus, changedBy, note);
                queueStatusNotification(connection, repairId, newStatus, note);
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    private void insertHistory(Connection connection, int repairId, String status, int employeeId, String note)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO repair_status_history (repair_id,status,changed_by,note) VALUES (?,?,?,?)")) {
            statement.setInt(1, repairId);
            statement.setString(2, status);
            statement.setInt(3, employeeId);
            statement.setString(4, note);
            statement.executeUpdate();
        }
    }

    private void queueStatusNotification(Connection connection, int repairId, String status, String note) throws SQLException {
        String subject = "Repair status update";
        String body = "Hello {name},\n\nYour repair update is ready.\n\n"
                + "Ticket: {ticket}\nDevice: {device}\nStatus: {status}\n\n"
                + "Progress note: {note}\n\nThank you for choosing Nova Mobile.";
        String sql = "INSERT INTO email_notification "
                + "(customer_id,repair_id,notification_type,recipient_email,subject,body) "
                + "SELECT c.customer_id,r.repair_id,'REPAIR_STATUS',c.email,?,REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(?, '{name}', c.name), '{ticket}', r.repair_number), '{device}', r.device_model), '{status}', ?), '{note}', ?) FROM repair r "
                + "JOIN customer c ON c.customer_id=r.customer_id "
                + "WHERE r.repair_id=? AND c.email IS NOT NULL AND TRIM(c.email)<>''";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, subject);
            statement.setString(2, body);
            statement.setString(3, status.replace('_', ' '));
            statement.setString(4, note == null ? "Status updated." : note);
            statement.setInt(5, repairId);
            statement.executeUpdate();
        }
    }

    private String emptyToNull(String value) { return value == null || value.trim().isEmpty() ? null : value.trim(); }
}
