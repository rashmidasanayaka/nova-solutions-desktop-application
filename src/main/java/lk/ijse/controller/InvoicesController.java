package lk.ijse.controller;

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
import lk.ijse.service.InvoiceService;
import lk.ijse.util.IconUtil;
import lk.ijse.util.ValidationUtil;
import lk.ijse.view.AppAlert;
import lk.ijse.view.RecordTable;
import java.sql.SQLException;
import java.util.List;

/** Lists invoices created automatically when a sale is completed. */
public class InvoicesController {
    private final InvoiceService invoiceService = new InvoiceService();
    @FXML private Label statusLabel;
    @FXML private Label recordCountLabel;
    @FXML private TextField searchField;
    @FXML private HBox statsRow;
    @FXML private RecordTable invoicesTable;
    @FXML private Button searchButton;

    @FXML private void initialize() {
        searchButton.setGraphic(IconUtil.create("search"));
        searchField.setOnAction(event -> searchInvoices());
        invoicesTable.setColumns(List.of("invoice_number", "sale_id", "customer_name", "invoice_date", "total", "status"),
                List.of("Invoice", "Sale #", "Customer", "Issued", "Total", "Status"));
        invoicesTable.setSingleAction("invoices", "View invoice summary", this::showInvoice);
    }

    void showInvoices() { searchField.clear(); loadInvoices(); }

    @FXML private void searchInvoices() {
        if (!ValidationUtil.isValidSearchText(searchField.getText())) {
            ValidationUtil.showError(searchField, "Search text must be 100 characters or fewer.");
            statusLabel.setText("Search text must be 100 characters or fewer."); return;
        }
        ValidationUtil.clearError(searchField); loadInvoices();
    }

    private void loadInvoices() {
        try {
            List<MasterRecord> records = invoiceService.search(searchField.getText());
            invoicesTable.setRecords(records);
            recordCountLabel.setText(records.size() + (records.size() == 1 ? " invoice" : " invoices"));
            showStats(invoiceService.getStats()); statusLabel.setText("");
        } catch (SQLException exception) { statusLabel.setText("Could not load invoices. Check the database connection and permissions."); }
    }

    private void showStats(List<MasterDataStat> stats) {
        statsRow.getChildren().clear();
        for (MasterDataStat stat : stats) {
            VBox card = new VBox(8); card.getStyleClass().add("record-stat-card");
            Label label = new Label(stat.getLabel()); label.getStyleClass().add("card-label");
            Label value = new Label(stat.getValue()); value.getStyleClass().add("record-stat-value");
            StackPane badge = new StackPane(IconUtil.create("invoices"));
            badge.getStyleClass().addAll("record-stat-icon-badge", "stat-badge-blue");
            HBox heading = new HBox(label, new Region(), badge); heading.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(heading.getChildren().get(1), Priority.ALWAYS);
            card.getChildren().addAll(heading, value); HBox.setHgrow(card, Priority.ALWAYS); statsRow.getChildren().add(card);
        }
    }

    private void showInvoice(MasterRecord invoice) {
        AppAlert.show(invoicesTable.getScene().getWindow(), "Invoice " + invoice.getValue("invoice_number"),
                "Sale: #" + invoice.getValue("sale_id") + "\nCustomer: " + invoice.getValue("customer_name")
                        + "\nIssued: " + invoice.getValue("invoice_date") + "\nTotal: Rs. "
                        + invoice.getValue("total") + "\nStatus: " + invoice.getValue("status"), "info");
    }
}
