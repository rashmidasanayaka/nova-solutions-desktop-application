package lk.ijse.model;

import java.math.BigDecimal;

/** A sale or repair that still has an unpaid balance. */
public class PaymentTransaction {
    private final int id;
    private final String type;
    private final String label;
    private final BigDecimal balance;

    public PaymentTransaction(int id, String type, String label, BigDecimal balance) {
        this.id = id; this.type = type; this.label = label; this.balance = balance;
    }
    public int getId() { return id; }
    public String getType() { return type; }
    public String getLabel() { return label; }
    public BigDecimal getBalance() { return balance; }
    @Override public String toString() { return label + " · Due Rs. " + balance.toPlainString(); }
}
