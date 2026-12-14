package lk.ijse.security;

import java.util.Set;

/** Keeps the sidebar simple by listing the sections each role can open. */
public final class RolePermissions {
    private RolePermissions() {
    }

    public static boolean canOpen(String roleName, String sectionName) {
        if ("Manager".equalsIgnoreCase(roleName)) {
            return true;
        }

        Set<String> allowedSections;
        switch (roleName) {
            case "Sales Employee":
                allowedSections = Set.of(
                        "Dashboard", "Customers", "Products", "Sales", "Payments", "Invoices");
                break;
            case "Inventory Assistant":
                allowedSections = Set.of(
                        "Dashboard", "Suppliers", "Categories", "Products",
                        "Inventory", "Purchases", "Reports");
                break;
            case "Repair Technician":
                allowedSections = Set.of("Dashboard", "Customers", "Repairs");
                break;
            case "Cashier":
                allowedSections = Set.of(
                        "Dashboard", "Customers", "Sales", "Payments", "Invoices");
                break;
            case "System Operator":
                allowedSections = Set.of("Dashboard", "Employees", "Notifications", "Settings");
                break;
            default:
                return false;
        }
        return allowedSections.contains(sectionName);
    }
}
