package lk.ijse.model;

/** Product and quantity selected at checkout. The database supplies the final price. */
public class SaleLine {
    private final int productId;
    private final String productName;
    private final int quantity;

    public SaleLine(int productId, String productName, int quantity) {
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
    }

    public int getProductId() { return productId; }
    public String getProductName() { return productName; }
    public int getQuantity() { return quantity; }
}
