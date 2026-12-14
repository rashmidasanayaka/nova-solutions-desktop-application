package lk.ijse.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import lk.ijse.App;
import lk.ijse.model.LoginUser;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.service.AuthService;
import lk.ijse.service.InventoryService;
import lk.ijse.util.IconUtil;
import lk.ijse.util.ValidationUtil;
import lk.ijse.view.AppAlert;
import lk.ijse.view.RecordTable;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Displays stock levels, low-stock products, and authorized stock adjustments. */
public class InventoryController {
    private final InventoryService inventoryService = new InventoryService();
    private final AuthService authService = new AuthService();

    @FXML private Label statusLabel;
    @FXML private Label recordCountLabel;
    @FXML private TextField searchField;
    @FXML private CheckBox lowStockOnlyCheck;
    @FXML private HBox statsRow;
    @FXML private RecordTable inventoryTable;
    @FXML private Button searchButton;

    private LoginUser currentUser;

    @FXML
    private void initialize() {
        searchButton.setGraphic(IconUtil.create("search"));
        searchField.setOnAction(event -> searchInventory());
        lowStockOnlyCheck.setOnAction(event -> searchInventory());
        inventoryTable.setColumns(
                List.of("product_code", "product_name", "category_name", "stock_quantity", "low_stock_threshold", "status"),
                List.of("Code", "Product", "Category", "In stock", "Reorder at", "Status"));
        inventoryTable.setSingleAction("inventory", "Adjust stock", this::adjustStock);
    }

    void setCurrentUser(LoginUser user) {
        currentUser = user;
    }

    void showInventory() {
        searchField.clear();
        lowStockOnlyCheck.setSelected(false);
        loadInventory();
    }

    @FXML
    private void searchInventory() {
        if (!ValidationUtil.isValidSearchText(searchField.getText())) {
            ValidationUtil.showError(searchField, "Search text must be 100 characters or fewer.");
            statusLabel.setText("Search text must be 100 characters or fewer.");
            searchField.requestFocus();
            return;
        }
        ValidationUtil.clearError(searchField);
        loadInventory();
    }

    private void loadInventory() {
        try {
            List<MasterRecord> records = inventoryService.searchProducts(
                    searchField.getText(), lowStockOnlyCheck.isSelected());
            inventoryTable.setRecords(records);
            recordCountLabel.setText(records.size() + (records.size() == 1 ? " product" : " products"));
            showStats(inventoryService.getStats());
            statusLabel.setText("");
        } catch (SQLException exception) {
            statusLabel.setText("Could not load inventory. Check the database connection and permissions.");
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
            StackPane iconBadge = new StackPane(IconUtil.create(inventoryStatIcon(stat.getLabel())));
            iconBadge.getStyleClass().addAll("record-stat-icon-badge", inventoryStatColor(stat.getLabel()));
            HBox heading = new HBox(label, new javafx.scene.layout.Region(), iconBadge);
            heading.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            HBox.setHgrow(heading.getChildren().get(1), Priority.ALWAYS);
            card.getChildren().addAll(heading, value);
            HBox.setHgrow(card, Priority.ALWAYS);
            statsRow.getChildren().add(card);
        }
    }

    private String inventoryStatIcon(String label) {
        String text = label.toLowerCase();
        if (text.contains("out of stock")) return "remove";
        if (text.contains("low stock")) return "inventory";
        return "products";
    }

    private String inventoryStatColor(String label) {
        String text = label.toLowerCase();
        if (text.contains("out of stock")) return "stat-badge-red";
        if (text.contains("low stock")) return "stat-badge-amber";
        return "stat-badge-blue";
    }

    private void adjustStock(MasterRecord product) {
        StockAdjustment adjustment = openAdjustmentDialog(product);
        if (adjustment == null || !confirmPassword()) return;
        try {
            inventoryService.setStockQuantity(product.getId(), adjustment.quantity,
                    currentUser.getEmployeeId(), adjustment.note);
            loadInventory();
            AppAlert.show(inventoryTable.getScene().getWindow(), "Stock updated",
                    "Inventory quantity and stock history were updated.", "success");
        } catch (SQLException exception) {
            String message = "45000".equals(exception.getSQLState())
                    ? exception.getMessage() : "The stock quantity could not be updated.";
            AppAlert.show(inventoryTable.getScene().getWindow(), "Stock update failed", message, "error");
        }
    }

    private StockAdjustment openAdjustmentDialog(MasterRecord product) {
        Dialog<StockAdjustment> dialog = new Dialog<>();
        dialog.setTitle("Adjust stock");
        dialog.setHeaderText(product.getValue("product_name") + " · " + product.getValue("product_code"));
        dialog.initOwner(inventoryTable.getScene().getWindow());
        ButtonType saveType = new ButtonType("Save adjustment", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(saveType, ButtonType.CANCEL);
        pane.setPrefWidth(500);
        applyDialogStyles(pane);

        TextField quantityField = new TextField(product.getValue("stock_quantity"));
        quantityField.setPromptText("New stock quantity");
        quantityField.getStyleClass().add("text-input");
        TextField noteField = new TextField();
        noteField.setPromptText("Reason for adjustment");
        noteField.getStyleClass().add("text-input");
        Label errorLabel = new Label();
        errorLabel.getStyleClass().add("dialog-error");
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        grid.setPadding(new javafx.geometry.Insets(10));
        ColumnConstraints labels = new ColumnConstraints(130);
        ColumnConstraints inputs = new ColumnConstraints();
        inputs.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labels, inputs);
        grid.add(new Label("Current quantity"), 0, 0);
        grid.add(new Label(product.getValue("stock_quantity")), 1, 0);
        grid.add(new Label("New quantity"), 0, 1);
        grid.add(quantityField, 1, 1);
        grid.add(new Label("Reason"), 0, 2);
        grid.add(noteField, 1, 2);
        VBox content = new VBox(10, grid, errorLabel);
        pane.setContent(content);
        quantityField.textProperty().addListener((observable, oldValue, newValue) -> {
            ValidationUtil.clearError(quantityField);
            errorLabel.setText("");
        });
        noteField.textProperty().addListener((observable, oldValue, newValue) -> {
            ValidationUtil.clearError(noteField);
            errorLabel.setText("");
        });
        Button saveButton = (Button) pane.lookupButton(saveType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            if (!ValidationUtil.isValidNonNegativeWholeNumber(quantityField.getText())) {
                showError(quantityField, errorLabel, "Enter a whole number of 0 or more.");
                event.consume();
            } else if (!ValidationUtil.isValidText(noteField.getText(), 3, 500)) {
                showError(noteField, errorLabel, "Enter a short reason (3 to 500 characters).");
                event.consume();
            } else if (quantityField.getText().trim().equals(product.getValue("stock_quantity"))) {
                showError(quantityField, errorLabel, "The new quantity must be different from the current quantity.");
                event.consume();
            }
        });
        dialog.setResultConverter(button -> button == saveType
                ? new StockAdjustment(Integer.parseInt(quantityField.getText().trim()), noteField.getText().trim())
                : null);
        Optional<StockAdjustment> result = dialog.showAndWait();
        return result.orElse(null);
    }

    private void showError(TextField field, Label errorLabel, String message) {
        ValidationUtil.showError(field, message);
        errorLabel.setText(message);
        field.requestFocus();
    }

    private boolean confirmPassword() {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("Confirm stock adjustment");
        dialog.setHeaderText("Enter your sign-in password to confirm this stock change.");
        dialog.initOwner(inventoryTable.getScene().getWindow());
        ButtonType confirmType = new ButtonType("Confirm", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(confirmType, ButtonType.CANCEL);
        applyDialogStyles(pane);
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Your password");
        passwordField.getStyleClass().add("text-input");
        Label errorLabel = new Label();
        errorLabel.getStyleClass().add("dialog-error");
        passwordField.textProperty().addListener((observable, oldValue, newValue) -> {
            ValidationUtil.clearError(passwordField);
            errorLabel.setText("");
        });
        pane.setContent(new VBox(10, new Label("This adjustment will be saved in stock history."), passwordField, errorLabel));
        Button confirmButton = (Button) pane.lookupButton(confirmType);
        confirmButton.addEventFilter(ActionEvent.ACTION, event -> {
            if (!ValidationUtil.isNotEmpty(passwordField.getText())) {
                showError(passwordField, errorLabel, "Enter your password to continue.");
                event.consume();
            }
        });
        dialog.setResultConverter(button -> button == confirmType ? passwordField.getText() : null);
        String password = dialog.showAndWait().orElse(null);
        if (password == null) return false;
        try {
            if (authService.verifyPassword(currentUser, password)) return true;
        } catch (java.security.GeneralSecurityException exception) {
            AppAlert.show(inventoryTable.getScene().getWindow(), "Password check failed",
                    "Could not verify your password.", "error");
            return false;
        }
        AppAlert.show(inventoryTable.getScene().getWindow(), "Password not accepted",
                "The password did not match your signed-in account.", "error");
        return false;
    }

    private void applyDialogStyles(DialogPane pane) {
        String stylesheet = App.class.getResource("styles.css").toExternalForm();
        if (!pane.getStylesheets().contains(stylesheet)) pane.getStylesheets().add(stylesheet);
    }

    private static class StockAdjustment {
        private final int quantity;
        private final String note;

        private StockAdjustment(int quantity, String note) {
            this.quantity = quantity;
            this.note = note;
        }
    }
}
