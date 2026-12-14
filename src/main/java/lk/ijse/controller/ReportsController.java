package lk.ijse.controller;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.service.ReportService;
import lk.ijse.util.IconUtil;
import lk.ijse.view.AppAlert;
import lk.ijse.view.RecordTable;
import java.io.File;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.time.format.DateTimeFormatter;

/** Generates date-filtered reports and exports them as PDF with JasperReports. */
public class ReportsController {
    private final ReportService reportService = new ReportService();
    @FXML private ComboBox<String> reportChoice;
    @FXML private DatePicker fromDatePicker;
    @FXML private DatePicker toDatePicker;
    @FXML private Label statusLabel;
    @FXML private Label recordCountLabel;
    @FXML private HBox statsRow;
    @FXML private RecordTable reportTable;
    @FXML private BarChart<String, Number> reportChart;
    @FXML private Button generateButton;
    @FXML private Button exportButton;
    private List<MasterRecord> currentRows = java.util.Collections.emptyList();

    @FXML private void initialize() {
        reportChoice.getItems().setAll("Sales", "Inventory", "Purchases", "Repairs", "Payments");
        reportChoice.setValue("Sales");
        fromDatePicker.setValue(LocalDate.now().minusDays(30));
        toDatePicker.setValue(LocalDate.now());
        reportChoice.setOnAction(event -> updateDateControls());
        generateButton.setGraphic(IconUtil.create("reports"));
        exportButton.setGraphic(IconUtil.create("invoices"));
        reportTable.setSingleAction("search", "View report row", this::showRow);
        updateDateControls();
    }

    void showReports() { generateReport(); }

    private void updateDateControls() {
        boolean inventoryReport = "Inventory".equals(reportChoice.getValue());
        fromDatePicker.setDisable(inventoryReport);
        toDatePicker.setDisable(inventoryReport);
    }

    @FXML private void generateReport() {
        String kind = reportChoice.getValue() == null ? "" : reportChoice.getValue().toUpperCase();
        LocalDate from = fromDatePicker.getValue();
        LocalDate to = toDatePicker.getValue();
        if (!"INVENTORY".equals(kind) && (from == null || to == null || from.isAfter(to))) {
            statusLabel.setText("Choose a start date that is on or before the end date.");
            return;
        }
        try {
            currentRows = reportService.load(kind, from, to);
            reportTable.setColumns(reportService.getColumns(kind), reportService.getColumnLabels(kind));
            reportTable.setRecords(currentRows);
            recordCountLabel.setText(currentRows.size() + (currentRows.size() == 1 ? " row" : " rows"));
            showStats(kind, currentRows.size(), from, to);
            showChart(kind, currentRows);
            statusLabel.setText("");
            exportButton.setDisable(false);
        } catch (SQLException exception) {
            statusLabel.setText("Could not load report data. Check the database connection and permissions.");
            exportButton.setDisable(true);
        } catch (IllegalArgumentException exception) {
            statusLabel.setText(exception.getMessage());
        }
    }

    private void showChart(String kind, List<MasterRecord> rows) {
        String key; boolean money;
        switch (kind) {
            case "SALES": key="sold_at"; money=true; break;
            case "PURCHASES": key="received_at"; money=true; break;
            case "REPAIRS": key="status"; money=false; break;
            case "PAYMENTS": key="status"; money=true; break;
            default: key="status"; money=false;
        }
        String valueKey = "SALES".equals(kind) ? "total" : "PURCHASES".equals(kind) ? "total_cost" : "PAYMENTS".equals(kind) ? "amount" : null;
        Map<String, Double> totals = new java.util.TreeMap<>();
        for (MasterRecord row : rows) {
            String label = row.getValue(key);
            if (label.length() > 10 && ("sold_at".equals(key) || "received_at".equals(key))) label = label.substring(0, 10);
            double value = 1;
            if (valueKey != null) try { value = Double.parseDouble(row.getValue(valueKey)); } catch (NumberFormatException ignored) { }
            totals.put(label, totals.getOrDefault(label, 0d) + value);
        }
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        totals.forEach((label, value) -> series.getData().add(new XYChart.Data<>(label, value)));
        reportChart.getData().setAll(series);
        reportChart.getYAxis().setLabel(money ? "Amount (Rs.)" : "Records");
    }

    private void showStats(String kind, int count, LocalDate from, LocalDate to) {
        statsRow.getChildren().clear();
        VBox card = new VBox(8); card.getStyleClass().add("record-stat-card");
        Label label = new Label(kind.substring(0,1) + kind.substring(1).toLowerCase() + " report rows");
        label.getStyleClass().add("card-label");
        Label value = new Label(String.valueOf(count)); value.getStyleClass().add("record-stat-value");
        StackPane badge = new StackPane(IconUtil.create("reports")); badge.getStyleClass().addAll("record-stat-icon-badge", "stat-badge-blue");
        HBox heading = new HBox(label, new Region(), badge); heading.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(heading.getChildren().get(1), Priority.ALWAYS);
        card.getChildren().addAll(heading, value); HBox.setHgrow(card, Priority.ALWAYS);
        statsRow.getChildren().add(card);
        Label period = new Label("INVENTORY".equals(kind) ? "Current stock snapshot" : from + " to " + to);
        period.getStyleClass().add("small-muted"); statsRow.getChildren().add(period);
    }

    @FXML private void exportPdf() {
        if (reportChoice.getValue() == null || currentRows == null) return;
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save report as PDF");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF document", "*.pdf"));
        chooser.setInitialFileName("NovaMobile_" + reportChoice.getValue().toLowerCase()
                + "_" + LocalDate.now() + ".pdf");
        File file = chooser.showSaveDialog(reportTable.getScene().getWindow());
        if (file == null) return;
        try {
            reportService.exportPdf(reportChoice.getValue().toUpperCase(), fromDatePicker.getValue(),
                    toDatePicker.getValue(), currentRows, Path.of(file.getAbsolutePath()));
            AppAlert.show(reportTable.getScene().getWindow(), "Report exported",
                    "The PDF report was saved successfully.", "success");
        } catch (Exception exception) {
            AppAlert.show(reportTable.getScene().getWindow(), "Report export failed",
                    "Could not create the PDF report. Check the JasperReports dependency.", "error");
        }
    }

    private void showRow(MasterRecord row) {
        StringBuilder details = new StringBuilder();
        for (String column : reportService.getColumns(reportChoice.getValue().toUpperCase())) {
            details.append(column.replace('_', ' ')).append(": ").append(row.getValue(column)).append('\n');
        }
        AppAlert.show(reportTable.getScene().getWindow(), "Report row", details.toString(), "info");
    }
}
