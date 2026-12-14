package lk.ijse.controller;

import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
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
import lk.ijse.model.SaleLine;
import lk.ijse.model.SaleProduct;
import lk.ijse.service.SalesService;
import lk.ijse.util.IconUtil;
import lk.ijse.util.ValidationUtil;
import lk.ijse.view.AppAlert;
import lk.ijse.view.RecordTable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Product checkout with stock validation and automatic invoice creation. */
public class SalesController {
    private final SalesService salesService = new SalesService();
    @FXML private Label statusLabel;
    @FXML private Label recordCountLabel;
    @FXML private TextField searchField;
    @FXML private HBox statsRow;
    @FXML private RecordTable salesTable;
    @FXML private Button searchButton;
    @FXML private Button newSaleButton;
    private LoginUser currentUser;

    @FXML
    private void initialize() {
        searchButton.setGraphic(IconUtil.create("search"));
        newSaleButton.setGraphic(IconUtil.create("sales"));
        searchField.setOnAction(event -> searchSales());
        salesTable.setColumns(
                List.of("sale_id", "invoice_number", "customer_name", "sale_date", "total", "status"),
                List.of("Sale #", "Invoice", "Customer", "Date", "Total", "Status"));
        salesTable.setSingleAction("invoices", "View invoice summary", this::showInvoiceSummary);
    }

    void setCurrentUser(LoginUser user) { currentUser = user; }

    void showSales() { searchField.clear(); loadSales(); }

    @FXML
    private void searchSales() {
        if (!ValidationUtil.isValidSearchText(searchField.getText())) {
            ValidationUtil.showError(searchField, "Search text must be 100 characters or fewer.");
            statusLabel.setText("Search text must be 100 characters or fewer.");
            return;
        }
        ValidationUtil.clearError(searchField);
        loadSales();
    }

    private void loadSales() {
        try {
            List<MasterRecord> records = salesService.search(searchField.getText());
            salesTable.setRecords(records);
            recordCountLabel.setText(records.size() + (records.size() == 1 ? " sale" : " sales"));
            showStats(salesService.getStats());
            statusLabel.setText("");
        } catch (SQLException exception) {
            statusLabel.setText("Could not load sales. Check the database connection and permissions.");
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
            String iconName = stat.getLabel().contains("Units") ? "inventory" : "sales";
            StackPane badge = new StackPane(IconUtil.create(iconName));
            badge.getStyleClass().addAll("record-stat-icon-badge", "stat-badge-green");
            HBox heading = new HBox(label, new Region(), badge);
            heading.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(heading.getChildren().get(1), Priority.ALWAYS);
            card.getChildren().addAll(heading, value);
            HBox.setHgrow(card, Priority.ALWAYS);
            statsRow.getChildren().add(card);
        }
    }

    @FXML
    private void newSale() {
        SaleDraft draft = openCheckoutDialog();
        if (draft == null) return;
        if (!AppAlert.confirm(salesTable.getScene().getWindow(), "Complete sale",
                "Complete this sale, update stock, and create its invoice?")) return;
        try {
            String invoiceNumber = salesService.completeSale(draft.customerId,
                    currentUser.getEmployeeId(), draft.notes, draft.lines);
            loadSales();
            AppAlert.show(salesTable.getScene().getWindow(), "Sale completed",
                    "The sale was saved and the invoice " + invoiceNumber + " was created.", "success");
        } catch (SQLException exception) {
            String message = "45000".equals(exception.getSQLState())
                    ? exception.getMessage() : "The sale could not be completed.";
            AppAlert.show(salesTable.getScene().getWindow(), "Sale failed", message, "error");
        }
    }

    private SaleDraft openCheckoutDialog() {
        List<LookupOption> customers;
        List<SaleProduct> products;
        try {
            customers = salesService.getCustomers();
            products = salesService.getProducts();
        } catch (SQLException exception) {
            AppAlert.show(salesTable.getScene().getWindow(), "Checkout unavailable",
                    "Could not load customer and product options.", "error");
            return null;
        }
        if (products.isEmpty()) {
            AppAlert.show(salesTable.getScene().getWindow(), "No products available",
                    "There are no active products with stock available to sell.", "warning");
            return null;
        }

        Dialog<SaleDraft> dialog = new Dialog<>();
        dialog.setTitle("Quick sale");
        dialog.setHeaderText("Choose a customer and add products to the sale.");
        dialog.initOwner(salesTable.getScene().getWindow());
        ButtonType checkoutType = new ButtonType("Complete sale", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(checkoutType, ButtonType.CANCEL);
        pane.setPrefWidth(690);
        pane.setPrefHeight(590);
        pane.setMaxHeight(590);
        applyDialogStyles(pane);

        CheckBox walkInCheck = new CheckBox("Walk-in customer");
        walkInCheck.setSelected(true);
        ComboBox<LookupOption> customerChoice = new ComboBox<>(FXCollections.observableArrayList(customers));
        customerChoice.setPromptText("Choose a customer");
        customerChoice.setMaxWidth(Double.MAX_VALUE);
        customerChoice.getStyleClass().add("text-input");
        customerChoice.setDisable(true);
        walkInCheck.selectedProperty().addListener((observable, oldValue, selected) -> {
            customerChoice.setDisable(selected);
            if (selected) customerChoice.setValue(null);
        });
        ComboBox<SaleProduct> productChoice = new ComboBox<>(FXCollections.observableArrayList(products));
        productChoice.setPromptText("Choose product");
        productChoice.setMaxWidth(Double.MAX_VALUE);
        productChoice.getStyleClass().add("text-input");
        TextField quantityField = new TextField();
        quantityField.setPromptText("Quantity");
        quantityField.getStyleClass().add("text-input");
        TextArea notesField = new TextArea();
        notesField.setPromptText("Optional note");
        notesField.setPrefRowCount(2);
        notesField.setWrapText(true);
        notesField.getStyleClass().add("text-input");
        VBox cartRows = new VBox(6);
        cartRows.getStyleClass().add("purchase-line-list");
        ScrollPane cartScroll = new ScrollPane(cartRows);
        cartScroll.setFitToWidth(true);
        cartScroll.setPrefHeight(120);
        cartScroll.setMaxHeight(120);
        cartScroll.setMinHeight(120);
        Label totalLabel = new Label("Sale total: Rs. 0.00");
        totalLabel.getStyleClass().add("record-stat-value");
        Label errorLabel = new Label();
        errorLabel.setWrapText(true);
        errorLabel.getStyleClass().add("dialog-error");
        List<SaleLine> lines = new ArrayList<>();
        List<CartEntry> entries = new ArrayList<>();
        Button addButton = new Button("Add to sale");
        addButton.getStyleClass().add("button-secondary");
        addButton.setOnAction(event -> {
            errorLabel.setText("");
            SaleProduct selected = productChoice.getValue();
            if (selected == null) {
                errorLabel.setText("Choose a product.");
                return;
            }
            if (!ValidationUtil.isValidNonNegativeWholeNumber(quantityField.getText())
                    || "0".equals(quantityField.getText().trim())) {
                errorLabel.setText("Enter a quantity of 1 or more.");
                ValidationUtil.showError(quantityField, errorLabel.getText());
                return;
            }
            int quantity = Integer.parseInt(quantityField.getText().trim());
            if (quantity > selected.getStock()) {
                errorLabel.setText("Only " + selected.getStock() + " units are available for this product.");
                return;
            }
            if (entries.stream().anyMatch(entry -> entry.product.getId() == selected.getId())) {
                errorLabel.setText("This product is already in the sale. Remove it to change the quantity.");
                return;
            }
            SaleLine line = new SaleLine(selected.getId(), selected.getName(), quantity);
            CartEntry entry = new CartEntry(selected, line);
            entries.add(entry);
            lines.add(line);
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("purchase-line-row");
            BigDecimal lineTotal = selected.getPrice().multiply(BigDecimal.valueOf(quantity));
            Label description = new Label(selected.getName() + " · " + quantity + " × Rs. "
                    + selected.getPrice().toPlainString() + " = Rs. " + lineTotal.toPlainString());
            description.setWrapText(true);
            HBox.setHgrow(description, Priority.ALWAYS);
            Button removeButton = new Button("Remove");
            removeButton.getStyleClass().add("link-button");
            removeButton.setOnAction(removeEvent -> {
                entries.remove(entry);
                lines.remove(line);
                cartRows.getChildren().remove(row);
                updateTotal(totalLabel, entries);
            });
            row.getChildren().addAll(description, removeButton);
            cartRows.getChildren().add(row);
            updateTotal(totalLabel, entries);
            productChoice.setValue(null);
            quantityField.clear();
            ValidationUtil.clearError(quantityField);
        });

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(10));
        ColumnConstraints labels = new ColumnConstraints(120);
        ColumnConstraints inputs = new ColumnConstraints();
        inputs.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labels, inputs);
        grid.add(walkInCheck, 0, 0);
        grid.add(customerChoice, 1, 0);
        grid.add(new Label("Product"), 0, 1);
        grid.add(productChoice, 1, 1);
        grid.add(new Label("Quantity"), 0, 2);
        grid.add(quantityField, 1, 2);
        grid.add(cartScroll, 1, 3);
        grid.add(addButton, 1, 4);
        grid.add(totalLabel, 1, 5);
        grid.add(new Label("Note"), 0, 6);
        grid.add(notesField, 1, 6);
        VBox content = new VBox(10, grid, errorLabel);
        pane.setContent(content);
        Button completeButton = (Button) pane.lookupButton(checkoutType);
        completeButton.addEventFilter(ActionEvent.ACTION, event -> {
            if (!walkInCheck.isSelected() && customerChoice.getValue() == null) {
                errorLabel.setText("Choose a customer or select walk-in customer.");
            } else if (lines.isEmpty()) {
                errorLabel.setText("Add at least one product.");
            } else if (notesField.getText().length() > 500) {
                errorLabel.setText("Note must be 500 characters or fewer.");
            } else return;
            event.consume();
        });
        dialog.setResultConverter(button -> button == checkoutType
                ? new SaleDraft(walkInCheck.isSelected() ? null : customerChoice.getValue().getId(),
                        notesField.getText().trim(), lines) : null);
        Optional<SaleDraft> result = dialog.showAndWait();
        return result.orElse(null);
    }

    private void updateTotal(Label label, List<CartEntry> entries) {
        BigDecimal total = BigDecimal.ZERO;
        for (CartEntry entry : entries) {
            total = total.add(entry.product.getPrice().multiply(BigDecimal.valueOf(entry.line.getQuantity())));
        }
        label.setText("Sale total: Rs. " + total.setScale(2, RoundingMode.HALF_UP).toPlainString());
    }

    private void showInvoiceSummary(MasterRecord sale) {
        AppAlert.show(salesTable.getScene().getWindow(), "Invoice " + sale.getValue("invoice_number"),
                "Sale: #" + sale.getValue("sale_id") + "\n"
                        + "Customer: " + sale.getValue("customer_name") + "\n"
                        + "Date: " + sale.getValue("sale_date") + "\n"
                        + "Total: Rs. " + sale.getValue("total"), "info");
    }

    private void applyDialogStyles(DialogPane pane) {
        String stylesheet = App.class.getResource("styles.css").toExternalForm();
        if (!pane.getStylesheets().contains(stylesheet)) pane.getStylesheets().add(stylesheet);
    }

    private static class CartEntry {
        private final SaleProduct product;
        private final SaleLine line;
        private CartEntry(SaleProduct product, SaleLine line) { this.product = product; this.line = line; }
    }

    private static class SaleDraft {
        private final Integer customerId;
        private final String notes;
        private final List<SaleLine> lines;
        private SaleDraft(Integer customerId, String notes, List<SaleLine> lines) {
            this.customerId = customerId;
            this.notes = notes;
            this.lines = new ArrayList<>(lines);
        }
    }
}
