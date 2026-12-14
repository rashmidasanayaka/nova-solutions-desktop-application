package lk.ijse.dao;

import lk.ijse.db.Database;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.NotificationMessage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Database outbox for repair and payment email notifications. */
public class NotificationDao {
    public List<NotificationMessage> getQueued() throws SQLException {
        List<NotificationMessage> messages = new ArrayList<>();
        String sql = "SELECT notification_id,recipient_email,subject,body FROM email_notification "
                + "WHERE status='QUEUED' ORDER BY created_at LIMIT 50";
        try (Connection connection = Database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet results = statement.executeQuery()) {
            while (results.next()) messages.add(new NotificationMessage(results.getInt(1), results.getString(2),
                    results.getString(3), results.getString(4)));
        }
        return messages;
    }

    public List<MasterDataStat> getStats() throws SQLException {
        List<MasterDataStat> stats = new ArrayList<>();
        try (Connection connection = Database.getConnection(); PreparedStatement statement = connection.prepareStatement(
                "SELECT COALESCE(SUM(status='QUEUED'),0),COALESCE(SUM(status='SENT'),0),COALESCE(SUM(status='FAILED'),0) FROM email_notification");
             ResultSet results = statement.executeQuery()) {
            if (results.next()) {
                stats.add(new MasterDataStat("Queued", String.valueOf(results.getInt(1))));
                stats.add(new MasterDataStat("Sent", String.valueOf(results.getInt(2))));
                stats.add(new MasterDataStat("Failed", String.valueOf(results.getInt(3))));
            }
        }
        return stats;
    }

    public List<MasterRecord> search(String text) throws SQLException {
        String query = text == null ? "" : text.trim();
        String sql = "SELECT notification_id,recipient_email,subject,notification_type,status,created_at "
                + "FROM email_notification WHERE (?='' OR recipient_email LIKE ? OR subject LIKE ? OR status LIKE ?) "
                + "ORDER BY created_at DESC LIMIT 100";
        List<MasterRecord> records = new ArrayList<>();
        try (Connection connection = Database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, query);
            for (int i = 2; i <= 4; i++) statement.setString(i, "%" + query + "%");
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    Map<String,String> values = new LinkedHashMap<>();
                    values.put("recipient", results.getString("recipient_email"));
                    values.put("subject", results.getString("subject"));
                    values.put("type", results.getString("notification_type"));
                    values.put("status", results.getString("status"));
                    values.put("created_at", results.getString("created_at"));
                    records.add(new MasterRecord(results.getInt("notification_id"), values));
                }
            }
        }
        return records;
    }

    public void setStatus(int id, String status, boolean markSent) throws SQLException {
        String sql = markSent
                ? "UPDATE email_notification SET status=?,sent_at=CURRENT_TIMESTAMP WHERE notification_id=?"
                : "UPDATE email_notification SET status=?,sent_at=NULL WHERE notification_id=?";
        try (Connection connection = Database.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status); statement.setInt(2, id); statement.executeUpdate();
        }
    }

    public int retryFailed() throws SQLException {
        try (Connection connection = Database.getConnection(); PreparedStatement statement = connection.prepareStatement(
                "UPDATE email_notification SET status='QUEUED',sent_at=NULL WHERE status='FAILED'")) {
            return statement.executeUpdate();
        }
    }
}
