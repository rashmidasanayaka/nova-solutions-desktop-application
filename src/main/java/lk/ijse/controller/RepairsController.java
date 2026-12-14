package lk.ijse.controller;

import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import lk.ijse.App;
import lk.ijse.model.LoginUser;
import lk.ijse.model.LookupOption;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.RepairDraft;
import lk.ijse.service.AuthService;
import lk.ijse.service.RepairService;
import lk.ijse.service.NotificationService;
import lk.ijse.util.IconUtil;
import lk.ijse.util.ValidationUtil;
import lk.ijse.view.AppAlert;
import lk.ijse.view.RecordTable;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Repair ticket intake, progress updates, and repair history. */
public class RepairsController {
    private final RepairService repairService = new RepairService();
    private final AuthService authService = new AuthService();
    private final NotificationService notificationService = new NotificationService();
    @FXML private Label statusLabel;
    @FXML private Label recordCountLabel;
    @FXML private TextField searchField;
    @FXML private HBox statsRow;
    @FXML private RecordTable repairsTable;
    @FXML private Button searchButton;
    @FXML private Button newRepairButton;
    private LoginUser currentUser;

    @FXML
    private void initialize() {
        searchButton.setGraphic(IconUtil.create("search"));
        newRepairButton.setGraphic(IconUtil.create("repairs"));
        searchField.setOnAction(event -> searchRepairs());
        repairsTable.setColumns(
                List.of("repair_number", "customer_name", "device_model", "technician_name", "status", "received_at"),
                List.of("Ticket", "Customer", "Device", "Technician", "Status", "Received"));
        repairsTable.setSingleAction("repairs", "Update status and view history", this::updateRepairStatus);
    }

    void setCurrentUser(LoginUser user) { currentUser = user; }
    void showRepairs() { searchField.clear(); loadRepairs(); }

    @FXML
    private void searchRepairs() {
        if (!ValidationUtil.isValidSearchText(searchField.getText())) {
            ValidationUtil.showError(searchField, "Search text must be 100 characters or fewer.");
            statusLabel.setText("Search text must be 100 characters or fewer.");
            return;
        }
        ValidationUtil.clearError(searchField);
        loadRepairs();
    }

    private void loadRepairs() {
        try {
            List<MasterRecord> records = repairService.search(searchField.getText());
            repairsTable.setRecords(records);
            recordCountLabel.setText(records.size() + (records.size() == 1 ? " ticket" : " tickets"));
            showStats(repairService.getStats());
            statusLabel.setText("");
        } catch (SQLException exception) {
            statusLabel.setText("Could not load repair tickets. Check the database connection and permissions.");
        }
    }

    private void showStats(List<MasterDataStat> stats) {
        statsRow.getChildren().clear();
        for (MasterDataStat stat : stats) {
            VBox card = new VBox(8);
            card.getStyleClass().add("record-stat-card");
            Label label = new Label(stat.getLabel());
            label.getStyleClass().add("card-label");
            Label value = new Label(stat.getValue());
            value.getStyleClass().add("record-stat-value");
            String key = stat.getLabel().contains("Completed") ? "invoices"
                    : stat.getLabel().contains("progress") ? "repairs" : "add";
            StackPane badge = new StackPane(IconUtil.create(key));
            badge.getStyleClass().addAll("record-stat-icon-badge", "stat-badge-blue");
            HBox heading = new HBox(label, new Region(), badge);
            heading.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(heading.getChildren().get(1), Priority.ALWAYS);
            card.getChildren().addAll(heading, value);
            HBox.setHgrow(card, Priority.ALWAYS);
            statsRow.getChildren().add(card);
        }
    }

    @FXML
    private void newRepair() {
        RepairDraft draft = openIntakeDialog();
        if (draft == null) return;
        try {
            String number = repairService.create(draft, currentUser.getEmployeeId());
            loadRepairs();
            notificationService.sendQueuedInBackground();
            AppAlert.show(repairsTable.getScene().getWindow(), "Repair received",
                    "Repair ticket " + number + " was created.", "success");
        } catch (SQLException exception) {
            AppAlert.show(repairsTable.getScene().getWindow(), "Repair could not be saved",
                    "Check the customer and technician records, then try again.", "error");
        }
    }

    private RepairDraft openIntakeDialog() {
        List<LookupOption> customers;
        List<LookupOption> technicians;
        try {
            customers = repairService.getCustomers();
            technicians = repairService.getTechnicians();
        } catch (SQLException exception) {
            AppAlert.show(repairsTable.getScene().getWindow(), "Repair form unavailable",
                    "Could not load customers and repair technicians.", "error");
            return null;
        }
        if (customers.isEmpty() || technicians.isEmpty()) {
            AppAlert.show(repairsTable.getScene().getWindow(), "Repair form unavailable",
                    customers.isEmpty() ? "Register a customer before creating a repair."
                            : "Add an active employee with a repair technician job role.", "warning");
            return null;
        }
        Dialog<RepairDraft> dialog = new Dialog<>();
        dialog.setTitle("New repair ticket");
        dialog.setHeaderText("Record the customer device and reported problem.");
        dialog.initOwner(repairsTable.getScene().getWindow());
        ButtonType saveType = new ButtonType("Create ticket", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(saveType, ButtonType.CANCEL);
        pane.setPrefWidth(620);
        applyDialogStyles(pane);
        ComboBox<LookupOption> customer = new ComboBox<>(FXCollections.observableArrayList(customers));
        ComboBox<LookupOption> technician = new ComboBox<>(FXCollections.observableArrayList(technicians));
        customer.setPromptText("Choose customer");
        technician.setPromptText("Assign technician");
        customer.setMaxWidth(Double.MAX_VALUE);
        technician.setMaxWidth(Double.MAX_VALUE);
        customer.getStyleClass().add("text-input");
        technician.getStyleClass().add("text-input");
        TextField deviceType = new TextField("Mobile phone");
        TextField model = new TextField(); model.setPromptText("Device model");
        TextField serial = new TextField(); serial.setPromptText("Optional IMEI or serial number");
        TextField condition = new TextField(); condition.setPromptText("Optional device condition");
        TextArea problem = new TextArea(); problem.setPromptText("Describe the reported problem"); problem.setPrefRowCount(3);
        TextField estimate = new TextField("0.00"); estimate.setPromptText("Estimated repair cost");
        for (TextField field : new TextField[]{deviceType, model, serial, condition, estimate}) {
            field.getStyleClass().add("text-input");
        }
        problem.getStyleClass().add("text-input");
        problem.setWrapText(true);
        Label error = new Label(); error.getStyleClass().add("dialog-error"); error.setWrapText(true);
        GridPane grid = new GridPane(); grid.setHgap(12); grid.setVgap(9);
        grid.setPadding(new Insets(10));
        ColumnConstraints labelColumn = new ColumnConstraints(140);
        ColumnConstraints inputColumn = new ColumnConstraints(); inputColumn.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labelColumn, inputColumn);
        grid.add(new Label("Customer"), 0, 0); grid.add(customer, 1, 0);
        grid.add(new Label("Technician"), 0, 1); grid.add(technician, 1, 1);
        grid.add(new Label("Device type"), 0, 2); grid.add(deviceType, 1, 2);
        grid.add(new Label("Device model"), 0, 3); grid.add(model, 1, 3);
        grid.add(new Label("IMEI / serial"), 0, 4); grid.add(serial, 1, 4);
        grid.add(new Label("Condition"), 0, 5); grid.add(condition, 1, 5);
        grid.add(new Label("Reported problem"), 0, 6); grid.add(problem, 1, 6);
        grid.add(new Label("Estimated cost"), 0, 7); grid.add(estimate, 1, 7);
        pane.setContent(new VBox(8, grid, error));
        Button save = (Button) pane.lookupButton(saveType);
        save.addEventFilter(ActionEvent.ACTION, event -> {
            String message = validateIntake(customer, technician, deviceType, model, serial, condition, problem, estimate);
            if (message != null) { error.setText(message); event.consume(); }
        });
        dialog.setResultConverter(button -> {
            if (button != saveType) return null;
            return new RepairDraft(customer.getValue().getId(), technician.getValue().getId(), deviceType.getText().trim(),
                    model.getText().trim(), serial.getText().trim(), condition.getText().trim(), problem.getText().trim(),
                    new BigDecimal(estimate.getText().trim()));
        });
        Optional<RepairDraft> result = dialog.showAndWait();
        return result.orElse(null);
    }

    private String validateIntake(ComboBox<LookupOption> customer, ComboBox<LookupOption> technician,
                                  TextField type, TextField model, TextField serial, TextField condition,
                                  TextArea problem, TextField estimate) {
        if (customer.getValue() == null) return "Choose a customer.";
        if (technician.getValue() == null) return "Choose a repair technician.";
        if (!ValidationUtil.isValidText(type.getText(), 2, 60)) return "Device type must be 2 to 60 characters.";
        if (!ValidationUtil.isValidText(model.getText(), 2, 100)) return "Device model must be 2 to 100 characters.";
        if (!optionalText(serial.getText(), 50)) return "IMEI or serial number must be 50 characters or fewer.";
        if (!optionalText(condition.getText(), 500)) return "Device condition must be 500 characters or fewer.";
        if (!ValidationUtil.isValidText(problem.getText(), 3, 500)) return "Describe the problem in 3 to 500 characters.";
        if (!ValidationUtil.isValidNonNegativeMoney(estimate.getText())) return "Estimated cost must be a non-negative amount.";
        BigDecimal amount = new BigDecimal(estimate.getText().trim());
        if (amount.scale() > 2 || amount.compareTo(new BigDecimal("99999999.99")) > 0)
            return "Estimated cost must fit the database amount limit.";
        return null;
    }

    private boolean optionalText(String value, int max) {
        return value == null || value.trim().isEmpty() || ValidationUtil.isValidText(value, 1, max);
    }

    private void updateRepairStatus(MasterRecord repair) {
        List<String> allowed = repairService.availableStatuses(repair.getValue("status"));
        List<String> history;
        try {
            history = repairService.getHistory(repair.getId());
        } catch (SQLException exception) {
            AppAlert.show(repairsTable.getScene().getWindow(), "History unavailable",
                    "Could not load repair status history.", "error");
            return;
        }
        if (allowed.isEmpty()) {
            AppAlert.show(repairsTable.getScene().getWindow(), repair.getValue("repair_number") + " history",
                    String.join("\n", history), "info");
            return;
        }
        Dialog<StatusUpdate> dialog = new Dialog<>();
        dialog.setTitle("Repair progress");
        dialog.setHeaderText(repair.getValue("repair_number") + " · " + repair.getValue("device_model"));
        dialog.initOwner(repairsTable.getScene().getWindow());
        ButtonType saveType = new ButtonType("Save status", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane(); pane.getButtonTypes().addAll(saveType, ButtonType.CANCEL);
        applyDialogStyles(pane);
        ComboBox<String> status = new ComboBox<>(FXCollections.observableArrayList(allowed));
        status.setValue(allowed.get(0)); status.setMaxWidth(Double.MAX_VALUE); status.getStyleClass().add("text-input");
        TextArea note = new TextArea(); note.setPromptText("What changed? Add a short progress note."); note.setPrefRowCount(2);
        note.getStyleClass().add("text-input");
        VBox historyBox = new VBox(5);
        for (String entry : history) {
            Label line = new Label(entry); line.setWrapText(true); line.getStyleClass().add("small-muted");
            historyBox.getChildren().add(line);
        }
        Label error = new Label(); error.getStyleClass().add("dialog-error");
        VBox content = new VBox(10, new Label("Current status: " + repair.getValue("status")), status,
                new Label("Status history"), historyBox, note, error);
        content.setPadding(new Insets(10)); pane.setContent(content); pane.setPrefWidth(560);
        Button save = (Button) pane.lookupButton(saveType);
        save.addEventFilter(ActionEvent.ACTION, event -> {
            if (!ValidationUtil.isValidText(note.getText(), 3, 500)) {
                error.setText("Enter a status note between 3 and 500 characters."); event.consume();
            }
        });
        dialog.setResultConverter(button -> button == saveType ? new StatusUpdate(status.getValue(), note.getText().trim()) : null);
        StatusUpdate update = dialog.showAndWait().orElse(null);
        if (update == null || !confirmPassword()) return;
        try {
            repairService.changeStatus(repair, update.status, currentUser.getEmployeeId(), update.note);
            loadRepairs();
            notificationService.sendQueuedInBackground();
            AppAlert.show(repairsTable.getScene().getWindow(), "Repair status updated",
                    "The status and repair history were saved.", "success");
        } catch (SQLException exception) {
            AppAlert.show(repairsTable.getScene().getWindow(), "Status update failed",
                    "The status could not be updated. Reload the list and try again.", "error");
        }
    }

    private boolean confirmPassword() {
        Dialog<String> dialog = new Dialog<>(); dialog.setTitle("Confirm status update");
        dialog.setHeaderText("Enter your sign-in password to confirm this update.");
        dialog.initOwner(repairsTable.getScene().getWindow());
        ButtonType confirmType = new ButtonType("Confirm", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane(); pane.getButtonTypes().addAll(confirmType, ButtonType.CANCEL);
        applyDialogStyles(pane);
        PasswordField password = new PasswordField(); password.setPromptText("Your password"); password.getStyleClass().add("text-input");
        Label error = new Label(); error.getStyleClass().add("dialog-error");
        Button button = (Button) pane.lookupButton(confirmType);
        button.addEventFilter(ActionEvent.ACTION, event -> {
            if (!ValidationUtil.isNotEmpty(password.getText())) { error.setText("Enter your password."); event.consume(); }
        });
        pane.setContent(new VBox(10, password, error));
        dialog.setResultConverter(choice -> choice == confirmType ? password.getText() : null);
        String value = dialog.showAndWait().orElse(null);
        if (value == null) return false;
        try {
            if (authService.verifyPassword(currentUser, value)) return true;
        } catch (java.security.GeneralSecurityException exception) {
            AppAlert.show(repairsTable.getScene().getWindow(), "Password check failed", "Could not verify the password.", "error");
            return false;
        }
        AppAlert.show(repairsTable.getScene().getWindow(), "Password not accepted", "The password did not match your account.", "error");
        return false;
    }

    private void applyDialogStyles(DialogPane pane) {
        String stylesheet = App.class.getResource("styles.css").toExternalForm();
        if (!pane.getStylesheets().contains(stylesheet)) pane.getStylesheets().add(stylesheet);
    }

    private static class StatusUpdate {
        private final String status; private final String note;
        private StatusUpdate(String status, String note) { this.status = status; this.note = note; }
    }
}
