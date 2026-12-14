package lk.ijse.service;

import lk.ijse.dao.RepairDao;
import lk.ijse.model.LookupOption;
import lk.ijse.model.MasterDataStat;
import lk.ijse.model.MasterRecord;
import lk.ijse.model.RepairDraft;
import lk.ijse.util.ValidationUtil;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Repair request and status workflow rules. */
public class RepairService {
    private final RepairDao repairDao = new RepairDao();

    public List<LookupOption> getCustomers() throws SQLException { return repairDao.getCustomers(); }
    public List<LookupOption> getTechnicians() throws SQLException { return repairDao.getTechnicians(); }
    public List<MasterRecord> search(String text) throws SQLException { return repairDao.search(text); }
    public List<MasterDataStat> getStats() throws SQLException { return repairDao.getStats(); }
    public List<String> getHistory(int repairId) throws SQLException { return repairDao.getHistory(repairId); }

    public String create(RepairDraft draft, int receivedBy) throws SQLException {
        if (draft == null || draft.customerId < 1 || draft.technicianId < 1 || receivedBy < 1) {
            throw new IllegalArgumentException("Choose a customer and repair technician.");
        }
        if (!ValidationUtil.isValidText(draft.deviceType, 2, 60)
                || !ValidationUtil.isValidText(draft.deviceModel, 2, 100)
                || !optionalText(draft.serialNumber, 50)
                || !optionalText(draft.deviceCondition, 500)
                || !ValidationUtil.isValidText(draft.reportedProblem, 3, 500)
                || draft.estimatedCost == null || draft.estimatedCost.signum() < 0
                || draft.estimatedCost.scale() > 2
                || draft.estimatedCost.compareTo(new BigDecimal("99999999.99")) > 0) {
            throw new IllegalArgumentException("Review the device, problem, and estimated cost fields.");
        }
        return repairDao.create(draft, receivedBy);
    }

    public List<String> availableStatuses(String currentStatus) {
        switch (currentStatus) {
            case "RECEIVED": return Arrays.asList("DIAGNOSING", "IN_PROGRESS", "CANCELLED");
            case "DIAGNOSING": return Arrays.asList("WAITING_FOR_PARTS", "IN_PROGRESS", "CANCELLED");
            case "WAITING_FOR_PARTS": return Arrays.asList("IN_PROGRESS", "CANCELLED");
            case "IN_PROGRESS": return Arrays.asList("WAITING_FOR_PARTS", "COMPLETED", "CANCELLED");
            case "COMPLETED": return Collections.singletonList("HANDED_OVER");
            default: return Collections.emptyList();
        }
    }

    public void changeStatus(MasterRecord repair, String newStatus, int employeeId, String note)
            throws SQLException {
        List<String> allowed = availableStatuses(repair.getValue("status"));
        if (!allowed.contains(newStatus)) throw new IllegalArgumentException("That status change is not allowed.");
        if (employeeId < 1 || !ValidationUtil.isValidText(note, 3, 500)) {
            throw new IllegalArgumentException("Enter a status note between 3 and 500 characters.");
        }
        repairDao.changeStatus(repair.getId(), repair.getValue("status"), newStatus, employeeId, note.trim());
    }

    private boolean optionalText(String value, int max) {
        return value == null || value.trim().isEmpty() || ValidationUtil.isValidText(value, 1, max);
    }
}
