package lk.ijse.model;

import java.math.BigDecimal;

/** One product and quantity received from a supplier. */
public class PurchaseLine {
    private final int productId;
    private final String productName;
    private final int quantity;
    private final BigDecimal unitCost;

    public PurchaseLine(int productId, String productName, int quantity, BigDecimal unitCost) {
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.unitCost = unitCost;
    }

    public int getProductId() { return productId; }
    public String getProductName() { return productName; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitCost() { return unitCost; }
}
