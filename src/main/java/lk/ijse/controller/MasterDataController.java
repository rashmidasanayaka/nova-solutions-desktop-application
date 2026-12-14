package lk.ijse.controller;

import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import lk.ijse.App;
import lk.ijse.model.LoginUser;
import lk.ijse.model.LookupOption;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterDataType;
import lk.ijse.model.MasterRecord;
import lk.ijse.service.AuthService;
import lk.ijse.service.MasterDataService;
import lk.ijse.util.IconUtil;
import lk.ijse.util.ValidationUtil;
import lk.ijse.view.RecordTable;
import lk.ijse.view.AppAlert;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Add, search, edit, and remove actions for the basic shop records. */
public class MasterDataController {
    private final MasterDataService recordService = new MasterDataService();
    private final AuthService authService = new AuthService();

    @FXML private Label sectionDescriptionLabel;
    @FXML private Label statusLabel;
    @FXML private Label recordCountLabel;
    @FXML private TextField searchField;
    @FXML private HBox statsRow;
    @FXML private RecordTable recordsTable;
    @FXML private Button newRecordButton;
    @FXML private Button searchButton;

    private MasterDataType currentType;
    private LoginUser currentUser;

    @FXML
    private void initialize() {
        newRecordButton.setGraphic(IconUtil.create("add"));
        searchButton.setGraphic(IconUtil.create("search"));
        searchField.setOnAction(event -> searchRecords());
        recordsTable.setOnEdit(this::editRecord);
        recordsTable.setOnRemove(this::removeRecord);
    }

    void setCurrentUser(LoginUser user) {
        currentUser = user;
    }

    /** Called by the main window when one of the records sections is opened. */
    void showType(MasterDataType type) {
        currentType = type;
        sectionDescriptionLabel.setText("Manage " + type.getSectionName().toLowerCase() + ".");
        searchField.clear();
        recordsTable.setColumns(type.getTableKeys(), type.getTableLabels());
        loadData();
    }

    @FXML
    private void searchRecords() {
        if (!ValidationUtil.isValidSearchText(searchField.getText())) {
            ValidationUtil.showError(searchField, "Search text must be 100 characters or fewer.");
            statusLabel.setText("Search text must be 100 characters or fewer.");
            searchField.requestFocus();
            return;
        }
        ValidationUtil.clearError(searchField);
        loadData();
    }

    @FXML
    private void newRecord() {
        Map<String, String> values = openRecordDialog(null);
        if (values == null) {
            return;
        }

        try {
            recordService.create(currentType, values);
            loadData();
            showAlert("success", "Record saved", "The new record was saved successfully.");
        } catch (SQLException exception) {
            showDatabaseError(exception, "The record could not be saved.");
        }
    }

    private void editRecord(MasterRecord record) {
        Map<String, String> values = openRecordDialog(record);
        if (values == null || !confirmPassword("Confirm update")) {
            return;
        }

        try {
            recordService.update(currentType, record.getId(), values);
            loadData();
            showAlert("success", "Record updated", "The record was updated successfully.");
        } catch (SQLException exception) {
            showDatabaseError(exception, "The record could not be updated.");
        }
    }

    private void removeRecord(MasterRecord record) {
        String action = removesPermanently() ? "permanently remove" : "mark this record inactive";
        String message = "Are you sure you want to " + action + "? You will need to enter your password.";
        if (!AppAlert.confirm(recordsTable.getScene().getWindow(), "Confirm removal", message)) {
            return;
        }
        if (!confirmPassword("Confirm removal")) {
            return;
        }

        try {
            recordService.remove(currentType, record.getId());
            loadData();
            showAlert("success", "Record removed",
                    removesPermanently()
                            ? "The record was removed successfully."
                            : "The record was marked inactive and kept for business history.");
        } catch (SQLException exception) {
            showDatabaseError(exception, "The record could not be removed.");
        }
    }

    private boolean removesPermanently() {
        return currentType == MasterDataType.CUSTOMERS || currentType == MasterDataType.CATEGORIES;
    }

    private void loadData() {
        if (currentType == null) {
            return;
        }
        try {
            List<MasterRecord> records = recordService.search(currentType, searchField.getText());
            recordsTable.setRecords(records);
            recordCountLabel.setText(records.size() + (records.size() == 1 ? " record" : " records"));
            showStats(recordService.getStats(currentType));
            statusLabel.setText("");
        } catch (SQLException exception) {
            statusLabel.setText("Could not load records. Check the database connection and permissions.");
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
            StackPane iconBadge = new StackPane(IconUtil.create(statIcon(stat.getLabel())));
            iconBadge.getStyleClass().addAll("record-stat-icon-badge", statBadgeColor(stat.getLabel()));
            HBox heading = new HBox(label, new javafx.scene.layout.Region(), iconBadge);
            heading.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            HBox.setHgrow(heading.getChildren().get(1), Priority.ALWAYS);
            card.getChildren().addAll(heading, value);
            HBox.setHgrow(card, Priority.ALWAYS);
            statsRow.getChildren().add(card);
        }
    }

    private String statIcon(String label) {
        String name = label.toLowerCase();
        if (name.contains("stock")) return "inventory";
        if (name.contains("inactive") || name.contains("empty")) return "remove";
        if (name.contains("nic") || name.contains("email")) return "customers";
        if (name.contains("categor")) return "categories";
        if (name.contains("active")) return "employees";
        return sectionIconName();
    }

    private String sectionIconName() {
        switch (currentType) {
            case CUSTOMERS: return "customers";
            case SUPPLIERS: return "suppliers";
            case CATEGORIES: return "categories";
            case PRODUCTS: return "products";
            default: return "employees";
        }
    }

    private String statBadgeColor(String label) {
        String name = label.toLowerCase();
        if (name.contains("inactive") || name.contains("out of stock")) return "stat-badge-red";
        if (name.contains("low stock") || name.contains("empty")) return "stat-badge-amber";
        if (name.contains("active") || name.contains("in use")) return "stat-badge-green";
        return "stat-badge-blue";
    }

    private boolean isTrue(String value) {
        return "true".equalsIgnoreCase(value) || "1".equals(value)
                || "active".equalsIgnoreCase(value);
    }

    private Map<String, String> openRecordDialog(MasterRecord existingRecord) {
        boolean editing = existingRecord != null;
        Dialog<Map<String, String>> dialog = new Dialog<>();
        dialog.setTitle(editing ? "Edit " + currentType.getSectionName() : "New " + currentType.getSectionName());
        dialog.setHeaderText(editing ? "Update the selected record" : "Enter the new record details");
        dialog.initOwner(recordsTable.getScene().getWindow());

        ButtonType saveType = new ButtonType(
                editing ? "Save changes" : "Save record", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(saveType, ButtonType.CANCEL);
        pane.setPrefWidth(540);
        applyDialogStyles(pane);

        DialogForm form;
        try {
            form = createForm(existingRecord);
        } catch (SQLException exception) {
            showDatabaseError(exception, "Could not load the form options.");
            return null;
        }
        pane.setContent(form.root);
        Button saveButton = (Button) pane.lookupButton(saveType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            if (!validateForm(form)) {
                event.consume();
            }
        });
        dialog.setResultConverter(button -> button == saveType ? collectFormValues(form) : null);
        Optional<Map<String, String>> result = dialog.showAndWait();
        return result.orElse(null);
    }

    private DialogForm createForm(MasterRecord existingRecord) throws SQLException {
        DialogForm form = new DialogForm();
        form.root.setSpacing(12);
        form.root.setPadding(new javafx.geometry.Insets(10));
        form.grid.setHgap(14);
        form.grid.setVgap(10);
        ColumnConstraints labels = new ColumnConstraints();
        labels.setMinWidth(135);
        ColumnConstraints inputs = new ColumnConstraints();
        inputs.setHgrow(Priority.ALWAYS);
        form.grid.getColumnConstraints().addAll(labels, inputs);

        List<String> keys = currentType.getFormKeys();
        List<String> labelsText = currentType.getFormLabels();
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            Label label = new Label(labelsText.get(i));
            label.getStyleClass().add("field-label");
            form.grid.add(label, 0, i);

            if ("category_id".equals(key)) {
                form.categoryField = new ComboBox<>();
                form.categoryField.setItems(FXCollections.observableArrayList(recordService.getCategories()));
                form.categoryField.setMaxWidth(Double.MAX_VALUE);
                form.categoryField.getStyleClass().add("text-input");
                form.categoryField.valueProperty().addListener((observable, oldValue, newValue) -> {
                    form.categoryField.getStyleClass().remove("invalid-input");
                    form.errorLabel.setText("");
                });
                if (existingRecord != null) {
                    String selectedCategoryId = existingRecord.getValue("category_id");
                    for (LookupOption option : form.categoryField.getItems()) {
                        if (String.valueOf(option.getId()).equals(selectedCategoryId)) {
                            form.categoryField.setValue(option);
                            break;
                        }
                    }
                }
                form.grid.add(form.categoryField, 1, i);
            } else if ("job_title".equals(key)) {
                ComboBox<String> jobRoleChoice = new ComboBox<>();
                jobRoleChoice.getStyleClass().add("text-input");
                jobRoleChoice.setMaxWidth(Double.MAX_VALUE);
                jobRoleChoice.setItems(FXCollections.observableArrayList(
                        "Manager", "Sales Employee", "Inventory Assistant",
                        "Repair Technician", "Cashier", "System Operator"));
                if (existingRecord != null) {
                    jobRoleChoice.setValue(existingRecord.getValue("job_title"));
                } else {
                    jobRoleChoice.setValue("Sales Employee");
                }
                jobRoleChoice.valueProperty().addListener((observable, oldValue, newValue) -> {
                    jobRoleChoice.getStyleClass().remove("invalid-input");
                    form.errorLabel.setText("");
                });
                form.choiceFields.put(key, jobRoleChoice);
                form.grid.add(jobRoleChoice, 1, i);
            } else if ("status".equals(key) || "is_active".equals(key)) {
                ComboBox<String> statusChoice = new ComboBox<>();
                statusChoice.getStyleClass().add("text-input");
                statusChoice.setMaxWidth(Double.MAX_VALUE);
                if ("status".equals(key)) {
                    statusChoice.setItems(FXCollections.observableArrayList("ACTIVE", "INACTIVE"));
                    statusChoice.setValue("ACTIVE");
                } else {
                    statusChoice.setItems(FXCollections.observableArrayList("Active", "Inactive"));
                    statusChoice.setValue("Active");
                }
                if (existingRecord != null) {
                    String activeValue = existingRecord.getValue(key);
                    if ("is_active".equals(key)) {
                        statusChoice.setValue(isTrue(activeValue) ? "Active" : "Inactive");
                    } else {
                        statusChoice.setValue(activeValue);
                    }
                }
                statusChoice.valueProperty().addListener((observable, oldValue, newValue) -> {
                    statusChoice.getStyleClass().remove("invalid-input");
                    form.errorLabel.setText("");
                });
                form.choiceFields.put(key, statusChoice);
                form.grid.add(statusChoice, 1, i);
            } else {
                TextField field = new TextField();
                field.getStyleClass().add("text-input");
                field.setMaxWidth(Double.MAX_VALUE);
                field.setPromptText(labelsText.get(i));
                if (existingRecord != null) {
                    field.setText(existingRecord.getValue(key));
                }
                field.textProperty().addListener((observable, oldValue, newValue) -> {
                    ValidationUtil.clearError(field);
                    form.errorLabel.setText("");
                });
                form.textFields.put(key, field);
                form.grid.add(field, 1, i);
            }
        }
        form.root.getChildren().addAll(form.grid, form.errorLabel);
        return form;
    }

    private boolean validateForm(DialogForm form) {
        clearFormErrors(form);
        switch (currentType) {
            case EMPLOYEES:
                return validName(form, "name") && validNic(form, "nic")
                        && optionalPhone(form, "contact_number")
                        && optionalText(form, "address", "Address must be 255 characters or fewer.", 255)
                        && validJobRole(form)
                        && validChoice(form, "status");
            case CUSTOMERS:
                return validName(form, "name") && optionalNic(form, "nic")
                        && validPhone(form, "contact_number") && optionalEmail(form, "email")
                        && optionalText(form, "address", "Address must be 255 characters or fewer.", 255);
            case SUPPLIERS:
                return validText(form, "name", "Enter a supplier name between 2 and 100 characters.", 2, 100)
                        && optionalEmail(form, "email") && optionalPhone(form, "contact_number")
                        && optionalText(form, "address", "Address must be 255 characters or fewer.", 255)
                        && validChoice(form, "status");
            case CATEGORIES:
                return validText(form, "category_name", "Enter a category name between 2 and 100 characters.", 2, 100);
            case PRODUCTS:
                return validProductCode(form) && validText(form, "product_name",
                        "Enter a product name between 2 and 150 characters.", 2, 150)
                        && validCategory(form) && validPrice(form) && validStockLevel(form)
                        && validChoice(form, "is_active");
            default:
                return false;
        }
    }

    private boolean validName(DialogForm form, String key) {
        TextInputControl field = form.textFields.get(key);
        if (!ValidationUtil.isValidName(field.getText())) {
            return showFieldError(form, field, "Enter a name using letters, spaces, apostrophes, or hyphens.");
        }
        return true;
    }

    private boolean validNic(DialogForm form, String key) {
        TextInputControl field = form.textFields.get(key);
        if (!ValidationUtil.isValidNic(field.getText())) {
            return showFieldError(form, field, "Enter a valid NIC: 9 digits and V/X, or 12 digits.");
        }
        return true;
    }

    private boolean optionalNic(DialogForm form, String key) {
        TextInputControl field = form.textFields.get(key);
        return !ValidationUtil.isNotEmpty(field.getText()) || validNic(form, key);
    }

    private boolean validPhone(DialogForm form, String key) {
        TextInputControl field = form.textFields.get(key);
        if (!ValidationUtil.isValidPhone(field.getText())) {
            return showFieldError(form, field, "Enter a valid phone number.");
        }
        return true;
    }

    private boolean optionalPhone(DialogForm form, String key) {
        TextInputControl field = form.textFields.get(key);
        return !ValidationUtil.isNotEmpty(field.getText()) || validPhone(form, key);
    }

    private boolean optionalEmail(DialogForm form, String key) {
        TextInputControl field = form.textFields.get(key);
        if (ValidationUtil.isNotEmpty(field.getText())
                && (field.getText().trim().length() > 150
                || !ValidationUtil.isValidEmail(field.getText()))) {
            return showFieldError(form, field, "Enter a valid email address.");
        }
        return true;
    }

    private boolean optionalText(DialogForm form, String key, String message, int maximumLength) {
        TextInputControl field = form.textFields.get(key);
        if (ValidationUtil.isNotEmpty(field.getText())
                && !ValidationUtil.isValidText(field.getText(), 1, maximumLength)) {
            return showFieldError(form, field, message);
        }
        return true;
    }

    private boolean validText(DialogForm form, String key, String message, int minimum, int maximum) {
        TextInputControl field = form.textFields.get(key);
        if (!ValidationUtil.isValidText(field.getText(), minimum, maximum)) {
            return showFieldError(form, field, message);
        }
        return true;
    }

    private boolean validProductCode(DialogForm form) {
        TextInputControl field = form.textFields.get("product_code");
        if (!ValidationUtil.isValidProductCode(field.getText())) {
            return showFieldError(form, field,
                    "Use 1-30 letters, numbers, dots, underscores, dashes, or slashes.");
        }
        return true;
    }

    private boolean validCategory(DialogForm form) {
        if (form.categoryField == null || form.categoryField.getValue() == null) {
            if (form.categoryField != null
                    && !form.categoryField.getStyleClass().contains("invalid-input")) {
                form.categoryField.getStyleClass().add("invalid-input");
            }
            form.errorLabel.setText("Choose a category. Add one from Categories if the list is empty.");
            return false;
        }
        return true;
    }

    private boolean validJobRole(DialogForm form) {
        ComboBox<String> choice = form.choiceFields.get("job_title");
        if (choice == null || choice.getValue() == null) {
            if (choice != null && !choice.getStyleClass().contains("invalid-input")) {
                choice.getStyleClass().add("invalid-input");
            }
            form.errorLabel.setText("Choose a job role.");
            return false;
        }
        return true;
    }

    private boolean validChoice(DialogForm form, String key) {
        ComboBox<String> choice = form.choiceFields.get(key);
        if (choice == null || choice.getValue() == null) {
            if (choice != null && !choice.getStyleClass().contains("invalid-input")) {
                choice.getStyleClass().add("invalid-input");
            }
            form.errorLabel.setText("Choose a status.");
            return false;
        }
        return true;
    }

    private boolean validPrice(DialogForm form) {
        TextInputControl field = form.textFields.get("selling_price");
        if (!ValidationUtil.isValidNonNegativeMoney(field.getText())) {
            return showFieldError(form, field, "Enter a non-negative price with up to 2 decimal places.");
        }
        BigDecimal price = new BigDecimal(field.getText().trim());
        if (Math.max(price.scale(), 0) > 2
                || price.compareTo(new BigDecimal("99999999.99")) > 0) {
            return showFieldError(form, field, "Price must fit the database limit (up to 2 decimal places).");
        }
        return true;
    }

    private boolean validStockLevel(DialogForm form) {
        TextInputControl field = form.textFields.get("low_stock_threshold");
        if (!ValidationUtil.isValidNonNegativeWholeNumber(field.getText())) {
            return showFieldError(form, field, "Enter a whole number of 0 or more for the low-stock level.");
        }
        return true;
    }

    private boolean showFieldError(DialogForm form, TextInputControl field, String message) {
        ValidationUtil.showError(field, message);
        form.errorLabel.setText(message);
        field.requestFocus();
        return false;
    }

    private void clearFormErrors(DialogForm form) {
        ValidationUtil.clearErrors(form.textFields.values().toArray(new TextInputControl[0]));
        if (form.categoryField != null) {
            form.categoryField.getStyleClass().remove("invalid-input");
        }
        for (ComboBox<String> choice : form.choiceFields.values()) {
            choice.getStyleClass().remove("invalid-input");
        }
        form.errorLabel.setText("");
    }

    private Map<String, String> collectFormValues(DialogForm form) {
        Map<String, String> values = new LinkedHashMap<>();
        for (Map.Entry<String, TextInputControl> field : form.textFields.entrySet()) {
            values.put(field.getKey(), field.getValue().getText().trim());
        }
        if (form.categoryField != null && form.categoryField.getValue() != null) {
            values.put("category_id", String.valueOf(form.categoryField.getValue().getId()));
        }
        for (Map.Entry<String, ComboBox<String>> choice : form.choiceFields.entrySet()) {
            String value = choice.getValue().getValue();
            if ("is_active".equals(choice.getKey())) {
                values.put(choice.getKey(), String.valueOf("Active".equals(value)));
            } else {
                values.put(choice.getKey(), value);
            }
        }
        return values;
    }

    private boolean confirmPassword(String title) {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText("Enter your sign-in password to confirm this change.");
        dialog.initOwner(recordsTable.getScene().getWindow());
        ButtonType confirmType = new ButtonType("Confirm", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(confirmType, ButtonType.CANCEL);
        applyDialogStyles(pane);
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Your password");
        passwordField.getStyleClass().add("text-input");
        Label passwordError = new Label();
        passwordError.getStyleClass().add("dialog-error");
        passwordField.textProperty().addListener((observable, oldValue, newValue) -> {
            ValidationUtil.clearError(passwordField);
            passwordError.setText("");
        });
        VBox content = new VBox(10,
                new Label("For security, confirm your identity before changing this record."),
                passwordField, passwordError);
        content.setPadding(new javafx.geometry.Insets(10));
        pane.setContent(content);
        Button confirmButton = (Button) pane.lookupButton(confirmType);
        confirmButton.addEventFilter(ActionEvent.ACTION, event -> {
            if (!ValidationUtil.isNotEmpty(passwordField.getText())) {
                ValidationUtil.showError(passwordField, "Enter your password to continue.");
                passwordError.setText("Enter your password to continue.");
                passwordField.requestFocus();
                event.consume();
            }
        });
        dialog.setResultConverter(button -> button == confirmType ? passwordField.getText() : null);

        String enteredPassword = dialog.showAndWait().orElse(null);
        if (enteredPassword == null) {
            return false;
        }
        if (enteredPassword.isEmpty()) {
            showAlert("warning", "Password required", "Enter your password to continue.");
            return false;
        }
        try {
            if (authService.verifyPassword(currentUser, enteredPassword)) {
                return true;
            }
        } catch (java.security.GeneralSecurityException exception) {
            showAlert("error", "Password check failed", "Could not verify your password.");
            return false;
        }
        showAlert("error", "Password not accepted", "The password did not match your signed-in account.");
        return false;
    }

    private void showDatabaseError(SQLException exception, String message) {
        if (exception.getErrorCode() == 1451 || exception.getErrorCode() == 1452) {
            showAlert("warning", "Record is in use",
                    "This record is linked to other shop records, so it cannot be removed or changed this way.");
        } else if ("45000".equals(exception.getSQLState())) {
            showAlert("warning", "Record is in use",
                    "This customer has sales or repair history. Keep it so the transaction history stays connected.");
        } else if (exception.getErrorCode() == 1062) {
            showAlert("warning", "Duplicate information",
                    "A record with the same NIC, product code, or category name already exists.");
        } else {
            showAlert("error", "Database action failed", message);
        }
    }

    private void showAlert(String kind, String title, String message) {
        AppAlert.show(recordsTable.getScene() == null ? null : recordsTable.getScene().getWindow(),
                title, message, kind);
    }

    private void applyDialogStyles(DialogPane pane) {
        String stylesheet = App.class.getResource("styles.css").toExternalForm();
        if (!pane.getStylesheets().contains(stylesheet)) {
            pane.getStylesheets().add(stylesheet);
        }
    }

    private static class DialogForm {
        private final VBox root = new VBox();
        private final GridPane grid = new GridPane();
        private final Label errorLabel = new Label();
        private final Map<String, TextInputControl> textFields = new LinkedHashMap<>();
        private final Map<String, ComboBox<String>> choiceFields = new LinkedHashMap<>();
        private ComboBox<LookupOption> categoryField;

        private DialogForm() {
            errorLabel.getStyleClass().add("dialog-error");
            errorLabel.setWrapText(true);
        }
    }
}
