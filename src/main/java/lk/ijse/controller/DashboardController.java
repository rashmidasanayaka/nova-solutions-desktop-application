package lk.ijse.controller;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import lk.ijse.model.DashboardData;
import lk.ijse.model.MasterRecord;
import lk.ijse.service.DashboardService;
import lk.ijse.util.IconUtil;
import java.sql.SQLException;
import java.util.List;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.HashMap;

/** Displays a quick summary and recent shop activity. */
public class DashboardController {
    private final DashboardService dashboardService = new DashboardService();
    @FXML private Label salesValue;
    @FXML private Label transactionsValue;
    @FXML private Label pendingRepairsValue;
    @FXML private Label lowStockValue;
    @FXML private Label customerCountValue;
    @FXML private Label statusLabel;
    @FXML private Label salesIcon;
    @FXML private Label transactionsIcon;
    @FXML private Label repairsIcon;
    @FXML private Label inventoryIcon;
    @FXML private Label customersIcon;
    @FXML private LineChart<String, Number> salesChart;
    @FXML private PieChart repairsChart;
    @FXML private VBox recentSalesList;
    @FXML private VBox repairsList;
    @FXML private VBox lowStockList;

    @FXML private void initialize() {
        salesIcon.setGraphic(IconUtil.create("sales"));
        transactionsIcon.setGraphic(IconUtil.create("purchases"));
        repairsIcon.setGraphic(IconUtil.create("repairs"));
        inventoryIcon.setGraphic(IconUtil.create("inventory"));
        customersIcon.setGraphic(IconUtil.create("customers"));
    }

    void loadDashboard() {
        try {
            DashboardData data = dashboardService.load();
            salesValue.setText("Rs. " + data.getStats().getOrDefault("sales_today", "0.00"));
            transactionsValue.setText(data.getStats().getOrDefault("transactions_today", "0"));
            pendingRepairsValue.setText(data.getStats().getOrDefault("pending_repairs", "0"));
            lowStockValue.setText(data.getStats().getOrDefault("low_stock", "0"));
            customerCountValue.setText(data.getStats().getOrDefault("total_customers", "0"));
            showSales(data.getRecentSales());
            showRepairs(data.getActiveRepairs());
            showLowStock(data.getLowStockProducts());
            showSalesTrend(data.getSalesTrend());
            showRepairStatus(data.getRepairStatusCounts());
            statusLabel.setText("");
        } catch (SQLException exception) {
            statusLabel.setText("Could not load the dashboard. Check the database connection.");
        }
    }

    private void showSalesTrend(List<MasterRecord> rows) {
        Map<LocalDate, Double> totals = new HashMap<>();
        for (MasterRecord row : rows) {
            try { totals.put(LocalDate.parse(row.getValue("sale_day")), Double.parseDouble(row.getValue("sales_total"))); }
            catch (RuntimeException ignored) { }
        }
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        DateTimeFormatter labelFormat = DateTimeFormatter.ofPattern("EEE d");
        LocalDate today = LocalDate.now();
        for (int offset = 6; offset >= 0; offset--) {
            LocalDate day = today.minusDays(offset);
            series.getData().add(new XYChart.Data<>(day.format(labelFormat), totals.getOrDefault(day, 0.0)));
        }
        salesChart.getData().setAll(series);
    }

    private void showRepairStatus(List<MasterRecord> rows) {
        repairsChart.getData().clear();
        for (MasterRecord row : rows) {
            String status = row.getValue("status").replace('_', ' ');
            repairsChart.getData().add(new PieChart.Data(status, Double.parseDouble(row.getValue("ticket_count"))));
        }
    }

    private void showSales(List<MasterRecord> sales) {
        recentSalesList.getChildren().clear();
        if (sales.isEmpty()) { addEmpty(recentSalesList, "No sales have been recorded yet."); return; }
        for (MasterRecord sale : sales) {
            Label invoice = new Label(sale.getValue("invoice_number")); invoice.getStyleClass().add("dashboard-row-title");
            Label total = new Label("Rs. " + sale.getValue("total")); total.getStyleClass().add("dashboard-row-value");
            HBox top = new HBox(invoice, new Region(), total); top.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(top.getChildren().get(1), Priority.ALWAYS);
            Label customer = new Label(sale.getValue("customer_name")); customer.getStyleClass().add("small-muted");
            Label detail = new Label(sale.getValue("sale_date") + " · " + sale.getValue("item_count") + " items");
            detail.getStyleClass().add("small-muted");
            VBox row = new VBox(5, top, customer, detail); row.getStyleClass().add("dashboard-list-row");
            recentSalesList.getChildren().add(row);
        }
    }

    private void showRepairs(List<MasterRecord> repairs) {
        repairsList.getChildren().clear();
        if (repairs.isEmpty()) { addEmpty(repairsList, "No active repair tickets."); return; }
        for (MasterRecord repair : repairs) {
            Label ticket = new Label(repair.getValue("repair_number")); ticket.getStyleClass().add("dashboard-row-value");
            Label status = new Label(repair.getValue("status").replace('_', ' '));
            status.getStyleClass().addAll("status-badge", "status-badge-amber");
            HBox heading = new HBox(ticket, new Region(), status); heading.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(heading.getChildren().get(1), Priority.ALWAYS);
            Label customer = new Label(repair.getValue("customer_name") + " · " + repair.getValue("device_model"));
            customer.setWrapText(true); customer.getStyleClass().add("small-muted");
            VBox row = new VBox(5, heading, customer); row.getStyleClass().add("dashboard-list-row");
            repairsList.getChildren().add(row);
        }
    }

    private void showLowStock(List<MasterRecord> products) {
        lowStockList.getChildren().clear();
        if (products.isEmpty()) { addEmpty(lowStockList, "No products are below their reorder levels."); return; }
        for (MasterRecord product : products) {
            Label name = new Label(product.getValue("product_name")); name.getStyleClass().add("dashboard-row-title");
            Label amount = new Label(product.getValue("stock_quantity") + " in stock");
            amount.getStyleClass().add("status-badge");
            amount.getStyleClass().add(Integer.parseInt(product.getValue("stock_quantity")) == 0
                    ? "status-badge-red" : "status-badge-amber");
            HBox row = new HBox(name, new Region(), amount); row.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(row.getChildren().get(1), Priority.ALWAYS);
            VBox item = new VBox(4, row, new Label(product.getValue("product_code") + " · "
                    + product.getValue("category_name") + " · reorder at " + product.getValue("low_stock_threshold")));
            item.getStyleClass().add("dashboard-list-row");
            item.getChildren().get(1).getStyleClass().add("small-muted");
            lowStockList.getChildren().add(item);
        }
    }

    private void addEmpty(VBox list, String text) {
        Label empty = new Label(text); empty.setWrapText(true); empty.getStyleClass().add("empty-message");
        VBox box = new VBox(empty); box.setAlignment(Pos.CENTER); box.setMinHeight(88);
        list.getChildren().add(box);
    }
}
