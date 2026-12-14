package lk.ijse.service;

import lk.ijse.dao.InventoryDao;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.util.ValidationUtil;

import java.sql.SQLException;
import java.util.List;

/** Inventory rules between the screen and inventory SQL. */
public class InventoryService {
    private final InventoryDao inventoryDao = new InventoryDao();

    public List<MasterRecord> searchProducts(String text, boolean lowStockOnly) throws SQLException {
        return inventoryDao.searchProducts(text, lowStockOnly);
    }

    public List<MasterDataStat> getStats() throws SQLException {
        return inventoryDao.getStats();
    }

    public void setStockQuantity(int productId, int quantity, int employeeId, String note)
            throws SQLException {
        if (quantity < 0) throw new IllegalArgumentException("Stock cannot be below zero.");
        if (productId < 1 || employeeId < 1) throw new IllegalArgumentException("Select a valid product and employee.");
        if (!ValidationUtil.isValidText(note, 3, 500)) {
            throw new IllegalArgumentException("Enter a reason between 3 and 500 characters.");
        }
        inventoryDao.setStockQuantity(productId, quantity, employeeId, note);
    }
}
