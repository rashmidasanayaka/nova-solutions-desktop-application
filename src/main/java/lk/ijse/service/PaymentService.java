package lk.ijse.service;

import lk.ijse.dao.PaymentDao;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.PaymentDraft;
import lk.ijse.model.PaymentTransaction;
import lk.ijse.util.ValidationUtil;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Payment rules and validation for sales and repair balances. */
public class PaymentService {
    private final PaymentDao paymentDao = new PaymentDao();
    public List<PaymentTransaction> getUnpaidSales() throws SQLException { return paymentDao.getUnpaidSales(); }
    public List<PaymentTransaction> getUnpaidRepairs() throws SQLException { return paymentDao.getUnpaidRepairs(); }
    public List<MasterRecord> search(String text) throws SQLException { return paymentDao.search(text); }
    public List<MasterDataStat> getStats() throws SQLException { return paymentDao.getStats(); }

    public void create(PaymentDraft draft, int employeeId) throws SQLException {
        if (draft == null || draft.transactionId < 1 || employeeId < 1
                || !("SALE".equals(draft.transactionType) || "REPAIR".equals(draft.transactionType))) {
            throw new IllegalArgumentException("Choose a valid sale or repair transaction.");
        }
        if (draft.amount == null || draft.amount.signum() <= 0 || draft.amount.scale() > 2
                || draft.amount.compareTo(new BigDecimal("99999999.99")) > 0) {
            throw new IllegalArgumentException("Payment must be a positive amount with up to 2 decimal places.");
        }
        if (draft.reference != null && draft.reference.length() > 50) throw new IllegalArgumentException("Reference must be 50 characters or fewer.");
        if (!Arrays.asList("CASH", "CARD", "BANK_TRANSFER", "ONLINE").contains(draft.method))
            throw new IllegalArgumentException("Choose a valid payment method.");
        if (!Arrays.asList("PENDING", "COMPLETED").contains(draft.status))
            throw new IllegalArgumentException("Choose Pending or Completed for a new payment.");
        paymentDao.create(draft, employeeId);
    }

    public List<String> allowedStatusChanges(String status) {
        if ("PENDING".equals(status)) return Arrays.asList("COMPLETED", "FAILED");
        if ("COMPLETED".equals(status)) return Collections.singletonList("REFUNDED");
        return Collections.emptyList();
    }

    public void updateStatus(int paymentId, String oldStatus, String newStatus) throws SQLException {
        if (!allowedStatusChanges(oldStatus).contains(newStatus)) throw new IllegalArgumentException("That status change is not allowed.");
        paymentDao.updateStatus(paymentId, newStatus);
    }
}
