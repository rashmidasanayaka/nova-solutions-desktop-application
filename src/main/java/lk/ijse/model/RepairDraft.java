package lk.ijse.model;

import java.math.BigDecimal;

/** Details collected when a customer's device is received for repair. */
public class RepairDraft {
    public final int customerId;
    public final int technicianId;
    public final String deviceType;
    public final String deviceModel;
    public final String serialNumber;
    public final String deviceCondition;
    public final String reportedProblem;
    public final BigDecimal estimatedCost;

    public RepairDraft(int customerId, int technicianId, String deviceType, String deviceModel,
                       String serialNumber, String deviceCondition, String reportedProblem,
                       BigDecimal estimatedCost) {
        this.customerId = customerId;
        this.technicianId = technicianId;
        this.deviceType = deviceType;
        this.deviceModel = deviceModel;
        this.serialNumber = serialNumber;
        this.deviceCondition = deviceCondition;
        this.reportedProblem = reportedProblem;
        this.estimatedCost = estimatedCost;
    }
}
