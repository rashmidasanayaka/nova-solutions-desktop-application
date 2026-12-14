package lk.ijse.model;

import java.math.BigDecimal;

/** Data collected to record a sale or repair payment. */
public class PaymentDraft {
    public final String transactionType;
    public final int transactionId;
    public final String reference;
    public final BigDecimal amount;
    public final String method;
    public final String status;

    public PaymentDraft(String transactionType, int transactionId, String reference,
                        BigDecimal amount, String method, String status) {
        this.transactionType = transactionType; this.transactionId = transactionId;
        this.reference = reference; this.amount = amount; this.method = method; this.status = status;
    }
}
