package lk.ijse.model;

import java.math.BigDecimal;

/** An active product with its current selling price and available stock. */
public class SaleProduct {
    private final int id;
    private final String productCode;
    private final String name;
    private final int stock;
    private final BigDecimal price;

    public SaleProduct(int id, String productCode, String name, int stock, BigDecimal price) {
        this.id = id;
        this.productCode = productCode;
        this.name = name;
        this.stock = stock;
        this.price = price;
    }

    public int getId() { return id; }
    public String getProductCode() { return productCode; }
    public String getName() { return name; }
    public int getStock() { return stock; }
    public BigDecimal getPrice() { return price; }

    @Override
    public String toString() {
        return productCode + " - " + name + " (" + stock + " in stock, Rs. " + price.toPlainString() + ")";
    }
}
