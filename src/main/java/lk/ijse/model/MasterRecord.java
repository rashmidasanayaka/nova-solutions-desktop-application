package lk.ijse.model;

import java.util.Map;

/** One row shown in the employees, customers, suppliers, categories, or products table. */
public class MasterRecord {
    private final int id;
    private final Map<String, String> values;

    public MasterRecord(int id, Map<String, String> values) {
        this.id = id;
        this.values = values;
    }

    public int getId() {
        return id;
    }

    public String getValue(String key) {
        String value = values.get(key);
        if ("is_active".equals(key) && value != null) {
            return "true".equalsIgnoreCase(value) || "1".equals(value) ? "Active" : "Inactive";
        }
        return value == null ? "" : value;
    }

    public Map<String, String> getValues() {
        return values;
    }
}
