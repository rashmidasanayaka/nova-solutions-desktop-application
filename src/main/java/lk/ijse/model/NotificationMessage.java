package lk.ijse.model;

/** One queued email notification. */
public class NotificationMessage {
    private final int id;
    private final String recipient;
    private final String subject;
    private final String body;

    public NotificationMessage(int id, String recipient, String subject, String body) {
        this.id = id; this.recipient = recipient; this.subject = subject; this.body = body;
    }
    public int getId() { return id; }
    public String getRecipient() { return recipient; }
    public String getSubject() { return subject; }
    public String getBody() { return body; }
}
