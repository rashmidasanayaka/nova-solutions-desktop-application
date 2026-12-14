package lk.ijse.model;

import java.util.Arrays;
import java.util.List;

/** Describes the basic information shown in each records screen. */
public enum MasterDataType {
    EMPLOYEES("Employees",
            new String[]{"name", "nic", "contact_number", "address", "job_title", "status"},
            new String[]{"Name", "NIC", "Contact", "Address", "Job role", "Status"},
            new String[]{"name", "nic", "contact_number", "job_title", "status"},
            new String[]{"Name", "NIC", "Contact", "Job role", "Status"}),
    CUSTOMERS("Customers",
            new String[]{"name", "nic", "contact_number", "email", "address"},
            new String[]{"Name", "NIC (optional)", "Contact number", "Email (optional)", "Address"},
            new String[]{"name", "nic", "contact_number", "email"},
            new String[]{"Name", "NIC", "Contact", "Email"}),
    SUPPLIERS("Suppliers",
            new String[]{"name", "email", "contact_number", "address", "status"},
            new String[]{"Supplier name", "Email (optional)", "Contact number", "Address", "Status"},
            new String[]{"name", "contact_number", "email", "status"},
            new String[]{"Supplier", "Contact", "Email", "Status"}),
    CATEGORIES("Categories",
            new String[]{"category_name"},
            new String[]{"Category name"},
            new String[]{"category_name"},
            new String[]{"Category"}),
    PRODUCTS("Products",
            new String[]{"product_code", "product_name", "category_id", "selling_price", "low_stock_threshold", "is_active"},
            new String[]{"Product code", "Product name", "Category", "Selling price", "Low-stock level", "Status"},
            new String[]{"product_code", "product_name", "category_name", "selling_price", "stock_quantity", "low_stock_threshold", "is_active"},
            new String[]{"Code", "Product", "Category", "Price", "In stock", "Low-stock level", "Active"});

    private final String sectionName;
    private final String[] formKeys;
    private final String[] formLabels;
    private final String[] tableKeys;
    private final String[] tableLabels;

    MasterDataType(String sectionName, String[] formKeys, String[] formLabels,
                   String[] tableKeys, String[] tableLabels) {
        this.sectionName = sectionName;
        this.formKeys = formKeys;
        this.formLabels = formLabels;
        this.tableKeys = tableKeys;
        this.tableLabels = tableLabels;
    }

    public String getSectionName() {
        return sectionName;
    }

    public List<String> getFormKeys() {
        return Arrays.asList(formKeys);
    }

    public List<String> getFormLabels() {
        return Arrays.asList(formLabels);
    }

    public List<String> getTableKeys() {
        return Arrays.asList(tableKeys);
    }

    public List<String> getTableLabels() {
        return Arrays.asList(tableLabels);
    }

    public static MasterDataType fromSectionName(String sectionName) {
        for (MasterDataType type : values()) {
            if (type.sectionName.equals(sectionName)) {
                return type;
            }
        }
        return null;
    }
}
