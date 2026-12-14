package lk.ijse.service;

import lk.ijse.dao.SalesDao;
import lk.ijse.model.LookupOption;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.SaleLine;

import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Sales rules between the checkout screen and the database. */
public class SalesService {
    private final SalesDao salesDao = new SalesDao();

    public List<LookupOption> getCustomers() throws SQLException { return salesDao.getCustomers(); }
    public List<lk.ijse.model.SaleProduct> getProducts() throws SQLException { return salesDao.getProducts(); }
    public List<MasterRecord> search(String text) throws SQLException { return salesDao.search(text); }
    public List<MasterDataStat> getStats() throws SQLException { return salesDao.getStats(); }

    public String completeSale(Integer customerId, int employeeId, String notes, List<SaleLine> lines)
            throws SQLException {
        if (employeeId < 1 || lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("Add at least one product before checkout.");
        }
        if (notes != null && notes.length() > 500) throw new IllegalArgumentException("Notes must be 500 characters or fewer.");
        Set<Integer> ids = new HashSet<>();
        for (SaleLine line : lines) {
            if (line.getProductId() < 1 || line.getQuantity() < 1 || !ids.add(line.getProductId())) {
                throw new IllegalArgumentException("Each sale item must have a product and a valid quantity.");
            }
        }
        return salesDao.completeSale(customerId, employeeId, notes, lines);
    }
}
