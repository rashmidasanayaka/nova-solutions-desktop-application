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
import lk.ijse.model.PurchaseLine;
import lk.ijse.service.PurchaseService;
import lk.ijse.util.IconUtil;
import lk.ijse.util.ValidationUtil;
import lk.ijse.view.AppAlert;
import lk.ijse.view.RecordTable;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Creates supplier purchases and shows recent received purchases. */
public class PurchaseController {
    private final PurchaseService purchaseService = new PurchaseService();

    @FXML private Label statusLabel;
    @FXML private Label recordCountLabel;
    @FXML private TextField searchField;
    @FXML private HBox statsRow;
    @FXML private RecordTable purchasesTable;
    @FXML private Button searchButton;
    @FXML private Button newPurchaseButton;
    private LoginUser currentUser;

    @FXML
    private void initialize() {
        searchButton.setGraphic(IconUtil.create("search"));
        newPurchaseButton.setGraphic(IconUtil.create("add"));
        searchField.setOnAction(event -> searchPurchases());
        purchasesTable.setColumns(
                List.of("purchase_id", "supplier_name", "purchase_date", "item_count", "total_cost", "status"),
                List.of("Purchase #", "Supplier", "Received", "Items", "Total cost", "Status"));
        purchasesTable.setSingleAction("search", "View purchase summary", this::showPurchaseSummary);
    }

    void setCurrentUser(LoginUser user) { currentUser = user; }

    void showPurchases() {
        searchField.clear();
        loadPurchases();
    }

    @FXML
    private void searchPurchases() {
        if (!ValidationUtil.isValidSearchText(searchField.getText())) {
            ValidationUtil.showError(searchField, "Search text must be 100 characters or fewer.");
            statusLabel.setText("Search text must be 100 characters or fewer.");
            return;
        }
        ValidationUtil.clearError(searchField);
        loadPurchases();
    }

    private void loadPurchases() {
        try {
            List<MasterRecord> purchases = purchaseService.search(searchField.getText());
            purchasesTable.setRecords(purchases);
            recordCountLabel.setText(purchases.size() + (purchases.size() == 1 ? " purchase" : " purchases"));
            showStats(purchaseService.getStats());
            statusLabel.setText("");
        } catch (SQLException exception) {
            statusLabel.setText("Could not load purchases. Check the database connection and permissions.");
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
            StackPane badge = new StackPane(IconUtil.create(stat.getLabel().contains("Units") ? "inventory" : "purchases"));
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
    private void newPurchase() {
        PurchaseDraft draft = openPurchaseDialog();
        if (draft == null) return;
        if (!AppAlert.confirm(purchasesTable.getScene().getWindow(), "Receive supplier purchase",
                "Save this purchase and add its units to inventory?")) return;
        try {
            purchaseService.receivePurchase(draft.supplierId, currentUser.getEmployeeId(), draft.note, draft.lines);
            loadPurchases();
            AppAlert.show(purchasesTable.getScene().getWindow(), "Purchase received",
                    "The purchase was saved and inventory quantities were increased.", "success");
        } catch (SQLException exception) {
            String message = "45000".equals(exception.getSQLState())
                    ? exception.getMessage() : "The purchase could not be saved.";
            AppAlert.show(purchasesTable.getScene().getWindow(), "Purchase failed", message, "error");
        }
    }

    private PurchaseDraft openPurchaseDialog() {
        List<LookupOption> suppliers;
        List<LookupOption> products;
        try {
            suppliers = purchaseService.getSuppliers();
            products = purchaseService.getProducts();
        } catch (SQLException exception) {
            AppAlert.show(purchasesTable.getScene().getWindow(), "Purchase form unavailable",
                    "Could not load active suppliers and products.", "error");
            return null;
        }
        if (suppliers.isEmpty() || products.isEmpty()) {
            AppAlert.show(purchasesTable.getScene().getWindow(), "Purchase form unavailable",
                    suppliers.isEmpty() ? "Add an active supplier before recording a purchase."
                            : "Add an active product before recording a purchase.", "warning");
            return null;
        }

        Dialog<PurchaseDraft> dialog = new Dialog<>();
        dialog.setTitle("New supplier purchase");
        dialog.setHeaderText("Enter the products received from the supplier.");
        dialog.initOwner(purchasesTable.getScene().getWindow());
        ButtonType saveType = new ButtonType("Receive purchase", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(saveType, ButtonType.CANCEL);
        pane.setPrefWidth(660);
        applyDialogStyles(pane);

        ComboBox<LookupOption> supplierChoice = new ComboBox<>(FXCollections.observableArrayList(suppliers));
        supplierChoice.setMaxWidth(Double.MAX_VALUE);
        supplierChoice.setPromptText("Choose supplier");
        supplierChoice.getStyleClass().add("text-input");
        ComboBox<LookupOption> productChoice = new ComboBox<>(FXCollections.observableArrayList(products));
        productChoice.setMaxWidth(Double.MAX_VALUE);
        productChoice.setPromptText("Choose product");
        productChoice.getStyleClass().add("text-input");
        TextField quantityField = new TextField();
        quantityField.setPromptText("Quantity");
        quantityField.getStyleClass().add("text-input");
        TextField costField = new TextField();
        costField.setPromptText("Unit cost");
        costField.getStyleClass().add("text-input");
        TextArea noteField = new TextArea();
        noteField.setPromptText("Optional note");
        noteField.setPrefRowCount(2);
        noteField.setWrapText(true);
        noteField.getStyleClass().add("text-input");
        Label errorLabel = new Label();
        errorLabel.setWrapText(true);
        errorLabel.getStyleClass().add("dialog-error");
        VBox itemRows = new VBox(6);
        itemRows.getStyleClass().add("purchase-line-list");
        Label totalLabel = new Label("Purchase total: 0.00");
        totalLabel.getStyleClass().add("record-stat-value");
        List<PurchaseLine> lines = new ArrayList<>();
        Button addLineButton = new Button("Add product");
        addLineButton.getStyleClass().add("button-secondary");
        addLineButton.setOnAction(event -> {
            errorLabel.setText("");
            if (productChoice.getValue() == null) {
                errorLabel.setText("Choose a product.");
                return;
            }
            if (!ValidationUtil.isValidNonNegativeWholeNumber(quantityField.getText())
                    || "0".equals(quantityField.getText().trim())) {
                errorLabel.setText("Enter a quantity of 1 or more.");
                ValidationUtil.showError(quantityField, errorLabel.getText());
                return;
            }
            if (!ValidationUtil.isValidNonNegativeMoney(costField.getText())) {
                errorLabel.setText("Enter a unit cost with up to 2 decimal places.");
                ValidationUtil.showError(costField, errorLabel.getText());
                return;
            }
            LookupOption selected = productChoice.getValue();
            if (lines.stream().anyMatch(line -> line.getProductId() == selected.getId())) {
                errorLabel.setText("This product is already in the purchase. Remove it to change the quantity.");
                return;
            }
            BigDecimal cost = new BigDecimal(costField.getText().trim());
            if (cost.compareTo(new BigDecimal("99999999.99")) > 0) {
                errorLabel.setText("Unit cost is above the supported database amount.");
                return;
            }
            int quantity = Integer.parseInt(quantityField.getText().trim());
            PurchaseLine line = new PurchaseLine(selected.getId(), selected.toString(), quantity, cost);
            lines.add(line);
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("purchase-line-row");
            Label description = new Label(line.getProductName() + " · " + quantity + " × " + cost.toPlainString());
            description.setWrapText(true);
            HBox.setHgrow(description, Priority.ALWAYS);
            Button remove = new Button("Remove");
            remove.getStyleClass().add("link-button");
            remove.setOnAction(removeEvent -> {
                lines.remove(line);
                itemRows.getChildren().remove(row);
                updateTotal(totalLabel, lines);
            });
            row.getChildren().addAll(description, remove);
            itemRows.getChildren().add(row);
            updateTotal(totalLabel, lines);
            productChoice.setValue(null);
            quantityField.clear();
            costField.clear();
            ValidationUtil.clearErrors(quantityField, costField);
        });

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        ColumnConstraints labelColumn = new ColumnConstraints(110);
        ColumnConstraints inputColumn = new ColumnConstraints();
        inputColumn.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labelColumn, inputColumn);
        grid.add(new Label("Supplier"), 0, 0);
        grid.add(supplierChoice, 1, 0);
        grid.add(new Label("Product"), 0, 1);
        grid.add(productChoice, 1, 1);
        grid.add(new Label("Quantity"), 0, 2);
        grid.add(quantityField, 1, 2);
        grid.add(new Label("Unit cost"), 0, 3);
        grid.add(costField, 1, 3);
        grid.add(new Label("Items"), 0, 4);
        grid.add(itemRows, 1, 4);
        grid.add(addLineButton, 1, 5);
        grid.add(totalLabel, 1, 6);
        grid.add(new Label("Note"), 0, 7);
        grid.add(noteField, 1, 7);
        VBox content = new VBox(10, grid, errorLabel);
        content.setPadding(new Insets(10));
        pane.setContent(content);
        Button saveButton = (Button) pane.lookupButton(saveType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            if (supplierChoice.getValue() == null) errorLabel.setText("Choose a supplier.");
            else if (lines.isEmpty()) errorLabel.setText("Add at least one product.");
            else if (noteField.getText().length() > 500) errorLabel.setText("Note must be 500 characters or fewer.");
            else return;
            event.consume();
        });
        dialog.setResultConverter(button -> button == saveType
                ? new PurchaseDraft(supplierChoice.getValue().getId(), noteField.getText().trim(), lines) : null);
        Optional<PurchaseDraft> result = dialog.showAndWait();
        return result.orElse(null);
    }

    private void updateTotal(Label label, List<PurchaseLine> lines) {
        BigDecimal total = BigDecimal.ZERO;
        for (PurchaseLine line : lines) {
            total = total.add(line.getUnitCost().multiply(BigDecimal.valueOf(line.getQuantity())));
        }
        label.setText("Purchase total: " + total.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
    }

    private void showPurchaseSummary(MasterRecord purchase) {
        AppAlert.show(purchasesTable.getScene().getWindow(), "Purchase #" + purchase.getValue("purchase_id"),
                "Supplier: " + purchase.getValue("supplier_name") + "\n"
                        + "Received: " + purchase.getValue("purchase_date") + "\n"
                        + "Items: " + purchase.getValue("item_count") + "\n"
                        + "Total cost: " + purchase.getValue("total_cost"), "info");
    }

    private void applyDialogStyles(DialogPane pane) {
        String stylesheet = App.class.getResource("styles.css").toExternalForm();
        if (!pane.getStylesheets().contains(stylesheet)) pane.getStylesheets().add(stylesheet);
    }

    private static class PurchaseDraft {
        private final int supplierId;
        private final String note;
        private final List<PurchaseLine> lines;

        private PurchaseDraft(int supplierId, String note, List<PurchaseLine> lines) {
            this.supplierId = supplierId;
            this.note = note;
            this.lines = new ArrayList<>(lines);
        }
    }
}
