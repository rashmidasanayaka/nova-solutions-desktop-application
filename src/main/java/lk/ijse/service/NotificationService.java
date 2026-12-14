package lk.ijse.service;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lk.ijse.dao.NotificationDao;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.NotificationMessage;

import java.sql.SQLException;
import java.util.List;
import java.util.Properties;

/** Sends queued emails and records each result in the notification outbox. */
public class NotificationService {
    private static final String MAIL_HOST = "smtp-relay.brevo.com";
    private static final int MAIL_PORT = 587;
    private static final String MAIL_USER = "";
    private static final String MAIL_PASSWORD = "";
    private static final String MAIL_FROM = "dmkrashmidasanayaka@gmail.com";
    private final NotificationDao notificationDao = new NotificationDao();

    public List<MasterRecord> search(String text) throws SQLException { return notificationDao.search(text); }
    public List<MasterDataStat> getStats() throws SQLException { return notificationDao.getStats(); }
    public int retryFailed() throws SQLException { return notificationDao.retryFailed(); }

    public void sendQueuedInBackground() {
        Thread worker = new Thread(() -> {
            try { sendQueued(); } catch (SQLException | RuntimeException ignored) { }
        }, "notification-sender");
        worker.setDaemon(true);
        worker.start();
    }

    public int sendQueued() throws SQLException {
        Properties properties = new Properties();
        properties.put("mail.smtp.host", MAIL_HOST);
        properties.put("mail.smtp.port", String.valueOf(MAIL_PORT));
        properties.put("mail.smtp.auth", "true");
        properties.put("mail.smtp.starttls.enable", "true");
        properties.put("mail.smtp.connectiontimeout", "10000");
        properties.put("mail.smtp.timeout", "10000");
        Session session = Session.getInstance(properties, new Authenticator() {
            @Override protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(MAIL_USER, MAIL_PASSWORD);
            }
        });

        int sent = 0;
        for (NotificationMessage notification : notificationDao.getQueued()) {
            try {
                MimeMessage message = new MimeMessage(session);
                message.setFrom(new InternetAddress(MAIL_FROM));
                message.setRecipient(Message.RecipientType.TO, new InternetAddress(notification.getRecipient()));
                message.setSubject(notification.getSubject(), "UTF-8");
                message.setText(notification.getBody(), "UTF-8");
                Transport.send(message);
                notificationDao.setStatus(notification.getId(), "SENT", true);
                sent++;
            } catch (Exception exception) {
                System.err.println("Email failed for notification " + notification.getId()
                        + " (" + notification.getRecipient() + "): " + exception);
                notificationDao.setStatus(notification.getId(), "FAILED", false);
            }
        }
        return sent;
    }
}
