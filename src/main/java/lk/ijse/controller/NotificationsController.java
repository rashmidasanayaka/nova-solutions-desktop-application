package lk.ijse.controller;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.service.NotificationService;
import lk.ijse.util.IconUtil;
import lk.ijse.util.ValidationUtil;
import lk.ijse.view.AppAlert;
import lk.ijse.view.RecordTable;
import java.sql.SQLException;
import java.util.List;

/** Shows the notification outbox and sends queued messages when mail settings exist. */
public class NotificationsController {
    private final NotificationService notificationService = new NotificationService();
    @FXML private Label statusLabel;
    @FXML private Label recordCountLabel;
    @FXML private TextField searchField;
    @FXML private HBox statsRow;
    @FXML private RecordTable notificationsTable;
    @FXML private Button searchButton;
    @FXML private Button sendButton;
    @FXML private Button retryButton;

    @FXML private void initialize() {
        searchButton.setGraphic(IconUtil.create("search"));
        searchField.setOnAction(event -> searchNotifications());
        notificationsTable.setColumns(List.of("type", "recipient", "subject", "created_at", "status"),
                List.of("Type", "Recipient", "Subject", "Created", "Status"));
        notificationsTable.setSingleAction("invoices", "View notification", this::showNotification);
    }

    void showNotifications() { searchField.clear(); loadNotifications(); }

    @FXML private void searchNotifications() {
        if (!ValidationUtil.isValidSearchText(searchField.getText())) {
            ValidationUtil.showError(searchField, "Search text must be 100 characters or fewer.");
            statusLabel.setText("Search text must be 100 characters or fewer."); return;
        }
        ValidationUtil.clearError(searchField); loadNotifications();
    }

    private void loadNotifications() {
        try {
            List<MasterRecord> records = notificationService.search(searchField.getText());
            notificationsTable.setRecords(records);
            recordCountLabel.setText(records.size() + (records.size() == 1 ? " notification" : " notifications"));
            showStats(notificationService.getStats()); statusLabel.setText("");
        } catch (SQLException exception) { statusLabel.setText("Could not load notification history."); }
    }

    private void showStats(List<MasterDataStat> stats) {
        statsRow.getChildren().clear();
        for (MasterDataStat stat : stats) {
            VBox card = new VBox(8); card.getStyleClass().add("record-stat-card");
            Label label = new Label(stat.getLabel()); label.getStyleClass().add("card-label");
            Label value = new Label(stat.getValue()); value.getStyleClass().add("record-stat-value");
            String color = stat.getLabel().equals("Failed") ? "stat-badge-red"
                    : stat.getLabel().equals("Queued") ? "stat-badge-amber" : "stat-badge-green";
            StackPane badge = new StackPane(IconUtil.create("invoices")); badge.getStyleClass().addAll("record-stat-icon-badge", color);
            HBox heading = new HBox(label, new Region(), badge); heading.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(heading.getChildren().get(1), Priority.ALWAYS);
            card.getChildren().addAll(heading, value); HBox.setHgrow(card, Priority.ALWAYS); statsRow.getChildren().add(card);
        }
    }

    @FXML private void sendQueued() {
        sendButton.setDisable(true);
        Task<Integer> task = new Task<Integer>() {
            @Override protected Integer call() throws Exception { return notificationService.sendQueued(); }
        };
        task.setOnSucceeded(event -> {
            sendButton.setDisable(false); loadNotifications();
            AppAlert.show(notificationsTable.getScene().getWindow(), "Email queue processed",
                    task.getValue() + " queued notification(s) sent.", "success");
        });
        task.setOnFailed(event -> {
            sendButton.setDisable(false);
            AppAlert.show(notificationsTable.getScene().getWindow(), "Email is not configured",
                    "Check the SMTP settings in NotificationService.java, then try again.", "warning");
        });
        Thread thread = new Thread(task, "notification-screen-sender"); thread.setDaemon(true); thread.start();
    }

    @FXML private void retryFailed() {
        try {
            int count = notificationService.retryFailed(); loadNotifications();
            AppAlert.show(notificationsTable.getScene().getWindow(), "Notifications queued",
                    count + " failed notification(s) were returned to the queue.", "success");
        } catch (SQLException exception) {
            AppAlert.show(notificationsTable.getScene().getWindow(), "Retry failed",
                    "Could not return failed notifications to the queue.", "error");
        }
    }

    private void showNotification(MasterRecord record) {
        AppAlert.show(notificationsTable.getScene().getWindow(), record.getValue("type"),
                "To: " + record.getValue("recipient") + "\n" + record.getValue("subject")
                        + "\nStatus: " + record.getValue("status"), "info");
    }
}
