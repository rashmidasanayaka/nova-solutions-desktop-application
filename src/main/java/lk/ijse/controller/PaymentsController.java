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
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.PaymentDraft;
import lk.ijse.model.PaymentTransaction;
import lk.ijse.service.AuthService;
import lk.ijse.service.PaymentService;
import lk.ijse.service.NotificationService;
import lk.ijse.util.IconUtil;
import lk.ijse.util.ValidationUtil;
import lk.ijse.view.AppAlert;
import lk.ijse.view.RecordTable;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Records payments for sales or repairs and processes payment status changes. */
public class PaymentsController {
    private final PaymentService paymentService = new PaymentService();
    private final AuthService authService = new AuthService();
    private final NotificationService notificationService = new NotificationService();
    @FXML private Label statusLabel;
    @FXML private Label recordCountLabel;
    @FXML private TextField searchField;
    @FXML private HBox statsRow;
    @FXML private RecordTable paymentsTable;
    @FXML private Button searchButton;
    @FXML private Button newPaymentButton;
    private LoginUser currentUser;

    @FXML
    private void initialize() {
        searchButton.setGraphic(IconUtil.create("search"));
        newPaymentButton.setGraphic(IconUtil.create("payments"));
        searchField.setOnAction(event -> searchPayments());
        paymentsTable.setColumns(
                List.of("payment_ref", "customer_name", "transaction_ref", "payment_date", "amount", "method", "status"),
                List.of("Reference", "Customer", "Transaction", "Date", "Amount", "Method", "Status"));
        paymentsTable.setSingleAction("payments", "Update payment status", this::updatePaymentStatus);
    }

    void setCurrentUser(LoginUser user) { currentUser = user; }
    void showPayments() { searchField.clear(); loadPayments(); }

    @FXML
    private void searchPayments() {
        if (!ValidationUtil.isValidSearchText(searchField.getText())) {
            ValidationUtil.showError(searchField, "Search text must be 100 characters or fewer.");
            statusLabel.setText("Search text must be 100 characters or fewer.");
            return;
        }
        ValidationUtil.clearError(searchField);
        loadPayments();
    }

    private void loadPayments() {
        try {
            List<MasterRecord> records = paymentService.search(searchField.getText());
            paymentsTable.setRecords(records);
            recordCountLabel.setText(records.size() + (records.size() == 1 ? " payment" : " payments"));
            showStats(paymentService.getStats());
            statusLabel.setText("");
        } catch (SQLException exception) {
            statusLabel.setText("Could not load payments. Check the database connection and permissions.");
        }
    }

    private void showStats(List<MasterDataStat> stats) {
        statsRow.getChildren().clear();
        for (MasterDataStat stat : stats) {
            VBox card = new VBox(8); card.getStyleClass().add("record-stat-card");
            Label label = new Label(stat.getLabel()); label.getStyleClass().add("card-label");
            Label value = new Label(stat.getValue()); value.getStyleClass().add("record-stat-value");
            String iconName = stat.getLabel().contains("Pending") ? "invoices" : "payments";
            StackPane badge = new StackPane(IconUtil.create(iconName));
            badge.getStyleClass().addAll("record-stat-icon-badge", stat.getLabel().contains("Pending") ? "stat-badge-amber" : "stat-badge-blue");
            HBox heading = new HBox(label, new Region(), badge); heading.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(heading.getChildren().get(1), Priority.ALWAYS);
            card.getChildren().addAll(heading, value); HBox.setHgrow(card, Priority.ALWAYS);
            statsRow.getChildren().add(card);
        }
    }

    @FXML
    private void newPayment() {
        PaymentDraft draft = openPaymentDialog();
        if (draft == null) return;
        try {
            paymentService.create(draft, currentUser.getEmployeeId());
            loadPayments();
            notificationService.sendQueuedInBackground();
            AppAlert.show(paymentsTable.getScene().getWindow(), "Payment recorded",
                    "Payment was saved for the selected transaction.", "success");
        } catch (SQLException exception) {
            String message = "45000".equals(exception.getSQLState())
                    ? exception.getMessage() : "Payment could not be saved.";
            AppAlert.show(paymentsTable.getScene().getWindow(), "Payment failed", message, "error");
        }
    }

    private PaymentDraft openPaymentDialog() {
        Dialog<PaymentDraft> dialog = new Dialog<>();
        dialog.setTitle("Record payment"); dialog.setHeaderText("Apply a payment to a sale or repair.");
        dialog.initOwner(paymentsTable.getScene().getWindow());
        ButtonType saveType = new ButtonType("Record payment", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane(); pane.getButtonTypes().addAll(saveType, ButtonType.CANCEL);
        pane.setPrefWidth(590); applyDialogStyles(pane);
        ComboBox<String> typeChoice = new ComboBox<>(FXCollections.observableArrayList("SALE", "REPAIR"));
        typeChoice.setValue("SALE"); typeChoice.setMaxWidth(Double.MAX_VALUE); typeChoice.getStyleClass().add("text-input");
        ComboBox<PaymentTransaction> transactionChoice = new ComboBox<>();
        transactionChoice.setPromptText("Choose unpaid transaction"); transactionChoice.setMaxWidth(Double.MAX_VALUE);
        transactionChoice.getStyleClass().add("text-input");
        TextField reference = new TextField(); reference.setPromptText("Optional payment reference"); reference.getStyleClass().add("text-input");
        TextField amount = new TextField(); amount.setPromptText("Amount"); amount.getStyleClass().add("text-input");
        ComboBox<String> method = new ComboBox<>(FXCollections.observableArrayList("CASH", "CARD", "BANK_TRANSFER", "ONLINE"));
        method.setPromptText("Choose method"); method.setMaxWidth(Double.MAX_VALUE); method.getStyleClass().add("text-input");
        ComboBox<String> status = new ComboBox<>(FXCollections.observableArrayList("COMPLETED", "PENDING"));
        status.setValue("COMPLETED"); status.setMaxWidth(Double.MAX_VALUE); status.getStyleClass().add("text-input");
        Label error = new Label(); error.getStyleClass().add("dialog-error"); error.setWrapText(true);
        Runnable reloadOptions = () -> {
            try {
                List<PaymentTransaction> available = "SALE".equals(typeChoice.getValue())
                        ? paymentService.getUnpaidSales() : paymentService.getUnpaidRepairs();
                transactionChoice.setItems(FXCollections.observableArrayList(available));
                transactionChoice.setValue(null);
                if (available.isEmpty()) error.setText("There are no unpaid transactions of this type.");
                else error.setText("");
            } catch (SQLException exception) {
                error.setText("Could not load unpaid transactions.");
            }
        };
        typeChoice.setOnAction(event -> reloadOptions.run());
        reloadOptions.run();
        transactionChoice.valueProperty().addListener((observable, oldValue, selected) -> {
            if (selected != null) amount.setPromptText("Maximum due: " + selected.getBalance().toPlainString());
        });
        GridPane grid = new GridPane(); grid.setHgap(12); grid.setVgap(10); grid.setPadding(new Insets(10));
        ColumnConstraints labels = new ColumnConstraints(125); ColumnConstraints inputs = new ColumnConstraints();
        inputs.setHgrow(Priority.ALWAYS); grid.getColumnConstraints().addAll(labels, inputs);
        grid.add(new Label("Transaction type"),0,0); grid.add(typeChoice,1,0);
        grid.add(new Label("Sale or repair"),0,1); grid.add(transactionChoice,1,1);
        grid.add(new Label("Amount"),0,2); grid.add(amount,1,2);
        grid.add(new Label("Method"),0,3); grid.add(method,1,3);
        grid.add(new Label("Payment status"),0,4); grid.add(status,1,4);
        grid.add(new Label("Reference"),0,5); grid.add(reference,1,5);
        pane.setContent(new VBox(10, grid, error));
        Button save = (Button) pane.lookupButton(saveType);
        save.addEventFilter(ActionEvent.ACTION, event -> {
            if (transactionChoice.getValue() == null) error.setText("Choose an unpaid transaction.");
            else if (!ValidationUtil.isValidNonNegativeMoney(amount.getText())
                    || new BigDecimal(amount.getText().trim()).signum() <= 0
                    || new BigDecimal(amount.getText().trim()).scale() > 2) error.setText("Enter a positive amount with up to 2 decimal places.");
            else if (new BigDecimal(amount.getText().trim()).compareTo(transactionChoice.getValue().getBalance()) > 0)
                error.setText("Payment cannot be more than the current balance.");
            else if (reference.getText().length() > 50) error.setText("Reference must be 50 characters or fewer.");
            else if (method.getValue() == null) error.setText("Choose a payment method.");
            else return;
            event.consume();
        });
        dialog.setResultConverter(button -> button == saveType
                ? new PaymentDraft(typeChoice.getValue(), transactionChoice.getValue().getId(), reference.getText().trim(),
                        new BigDecimal(amount.getText().trim()), method.getValue(), status.getValue()) : null);
        Optional<PaymentDraft> result = dialog.showAndWait(); return result.orElse(null);
    }

    private void updatePaymentStatus(MasterRecord payment) {
        List<String> allowed = paymentService.allowedStatusChanges(payment.getValue("status"));
        if (allowed.isEmpty()) {
            AppAlert.show(paymentsTable.getScene().getWindow(), "Payment status",
                    "This payment is " + payment.getValue("status").toLowerCase() + " and cannot be changed.", "info");
            return;
        }
        ComboBox<String> status = new ComboBox<>(FXCollections.observableArrayList(allowed));
        status.setValue(allowed.get(0));
        Dialog<String> choiceDialog = new Dialog<>();
        choiceDialog.setTitle("Update payment status");
        choiceDialog.setHeaderText("Choose the new status for " + payment.getValue("payment_ref"));
        choiceDialog.initOwner(paymentsTable.getScene().getWindow());
        ButtonType saveType = new ButtonType("Continue", ButtonBar.ButtonData.OK_DONE);
        DialogPane choicePane = choiceDialog.getDialogPane();
        choicePane.getButtonTypes().addAll(saveType, ButtonType.CANCEL);
        applyDialogStyles(choicePane);
        status.setMaxWidth(Double.MAX_VALUE);
        status.getStyleClass().add("text-input");
        choicePane.setContent(new VBox(10, new Label("Current status: " + payment.getValue("status")), status));
        choiceDialog.setResultConverter(button -> button == saveType ? status.getValue() : null);
        String nextStatus = choiceDialog.showAndWait().orElse(null);
        if (nextStatus == null) return;
        if (!AppAlert.confirm(paymentsTable.getScene().getWindow(), "Update payment status",
                "Change " + payment.getValue("payment_ref") + " from " + payment.getValue("status")
                        + " to " + nextStatus + "? This requires your password.")) return;
        if (!confirmPassword()) return;
        try {
            paymentService.updateStatus(payment.getId(), payment.getValue("status"), nextStatus);
            loadPayments();
            notificationService.sendQueuedInBackground();
            AppAlert.show(paymentsTable.getScene().getWindow(), "Payment updated", "Payment status was updated.", "success");
        } catch (SQLException exception) {
            AppAlert.show(paymentsTable.getScene().getWindow(), "Payment update failed",
                    "Could not update this payment. Check its remaining balance.", "error");
        }
    }

    private boolean confirmPassword() {
        Dialog<String> dialog = new Dialog<>(); dialog.setTitle("Confirm payment update");
        dialog.setHeaderText("Enter your sign-in password to confirm."); dialog.initOwner(paymentsTable.getScene().getWindow());
        ButtonType confirmType = new ButtonType("Confirm", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane(); pane.getButtonTypes().addAll(confirmType, ButtonType.CANCEL);
        applyDialogStyles(pane); PasswordField password = new PasswordField(); password.setPromptText("Your password");
        password.getStyleClass().add("text-input"); Label error = new Label(); error.getStyleClass().add("dialog-error");
        Button button = (Button) pane.lookupButton(confirmType);
        button.addEventFilter(ActionEvent.ACTION, event -> { if (!ValidationUtil.isNotEmpty(password.getText())) { error.setText("Enter your password."); event.consume(); } });
        pane.setContent(new VBox(10, password, error));
        dialog.setResultConverter(choice -> choice == confirmType ? password.getText() : null);
        String value = dialog.showAndWait().orElse(null); if (value == null) return false;
        try { if (authService.verifyPassword(currentUser, value)) return true; }
        catch (java.security.GeneralSecurityException exception) {
            AppAlert.show(paymentsTable.getScene().getWindow(), "Password check failed", "Could not verify the password.", "error"); return false;
        }
        AppAlert.show(paymentsTable.getScene().getWindow(), "Password not accepted", "The password did not match your account.", "error");
        return false;
    }

    private void applyDialogStyles(DialogPane pane) {
        String stylesheet = App.class.getResource("styles.css").toExternalForm();
        if (!pane.getStylesheets().contains(stylesheet)) pane.getStylesheets().add(stylesheet);
    }
}
