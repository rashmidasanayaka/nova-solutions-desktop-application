package lk.ijse.service;

import lk.ijse.dao.PurchaseDao;
import lk.ijse.model.LookupOption;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.PurchaseLine;
import lk.ijse.util.ValidationUtil;

import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Purchase use cases and basic input rules. */
public class PurchaseService {
    private final PurchaseDao purchaseDao = new PurchaseDao();

    public List<LookupOption> getSuppliers() throws SQLException { return purchaseDao.getSuppliers(); }
    public List<LookupOption> getProducts() throws SQLException { return purchaseDao.getProducts(); }
    public List<MasterRecord> search(String text) throws SQLException { return purchaseDao.search(text); }
    public List<MasterDataStat> getStats() throws SQLException { return purchaseDao.getStats(); }

    public void receivePurchase(int supplierId, int employeeId, String note, List<PurchaseLine> lines)
            throws SQLException {
        if (supplierId < 1 || employeeId < 1 || lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("Choose a supplier and add at least one product.");
        }
        if (note != null && !note.trim().isEmpty() && !ValidationUtil.isValidText(note, 1, 500)) {
            throw new IllegalArgumentException("Purchase note must be 500 characters or fewer.");
        }
        Set<Integer> productIds = new HashSet<>();
        for (PurchaseLine line : lines) {
            if (line.getProductId() < 1 || line.getQuantity() < 1 || line.getUnitCost().signum() < 0
                    || line.getUnitCost().scale() > 2 || line.getUnitCost().compareTo(new java.math.BigDecimal("99999999.99")) > 0) {
                throw new IllegalArgumentException("Check each product, quantity, and unit cost.");
            }
            if (!productIds.add(line.getProductId())) {
                throw new IllegalArgumentException("Add each product only once to a purchase.");
            }
        }
        purchaseDao.receivePurchase(supplierId, employeeId, note, lines);
    }
}
