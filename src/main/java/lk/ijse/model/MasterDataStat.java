package lk.ijse.model;

/** One small number displayed above a records table. */
public class MasterDataStat {
    private final String label;
    private final String value;

    public MasterDataStat(String label, String value) {
        this.label = label;
        this.value = value;
    }

    public String getLabel() {
        return label;
    }

    public String getValue() {
        return value;
    }
}
