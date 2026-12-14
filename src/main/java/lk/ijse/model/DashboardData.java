package lk.ijse.model;

import java.util.List;
import java.util.Map;

/** Summary numbers and recent rows shown on the main dashboard. */
public class DashboardData {
    private final Map<String, String> stats;
    private final List<MasterRecord> recentSales;
    private final List<MasterRecord> activeRepairs;
    private final List<MasterRecord> lowStockProducts;
    private final List<MasterRecord> salesTrend;
    private final List<MasterRecord> repairStatusCounts;

    public DashboardData(Map<String, String> stats, List<MasterRecord> recentSales,
                         List<MasterRecord> activeRepairs, List<MasterRecord> lowStockProducts,
                         List<MasterRecord> salesTrend, List<MasterRecord> repairStatusCounts) {
        this.stats = stats; this.recentSales = recentSales;
        this.activeRepairs = activeRepairs; this.lowStockProducts = lowStockProducts;
        this.salesTrend = salesTrend; this.repairStatusCounts = repairStatusCounts;
    }
    public Map<String, String> getStats() { return stats; }
    public List<MasterRecord> getRecentSales() { return recentSales; }
    public List<MasterRecord> getActiveRepairs() { return activeRepairs; }
    public List<MasterRecord> getLowStockProducts() { return lowStockProducts; }
    public List<MasterRecord> getSalesTrend() { return salesTrend; }
    public List<MasterRecord> getRepairStatusCounts() { return repairStatusCounts; }
}
