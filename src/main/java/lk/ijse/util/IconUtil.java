package lk.ijse.util;

import javafx.scene.shape.FillRule;
import javafx.scene.shape.SVGPath;

/** Small built-in vector icons for the sidebar and action buttons. */
public final class IconUtil {
    private IconUtil() {
    }

    public static SVGPath create(String name) {
        SVGPath icon = new SVGPath();
        icon.setContent(pathFor(name));
        icon.setFillRule(FillRule.EVEN_ODD);
        icon.getStyleClass().add("app-icon");
        icon.setScaleX(0.72);
        icon.setScaleY(0.72);
        return icon;
    }

    public static SVGPath createForSection(String section) {
        switch (section) {
            case "Dashboard": return create("dashboard");
            case "Customers": return create("customers");
            case "Suppliers": return create("suppliers");
            case "Categories": return create("categories");
            case "Products": return create("products");
            case "Inventory": return create("inventory");
            case "Purchases": return create("purchases");
            case "Sales": return create("sales");
            case "Repairs": return create("repairs");
            case "Payments": return create("payments");
            case "Invoices": return create("invoices");
            case "Employees": return create("employees");
            case "Reports": return create("reports");
            case "Notifications": return create("invoices");
            case "Settings": return create("settings");
            default: return create("dashboard");
        }
    }

    private static String pathFor(String name) {
        switch (name) {
            case "dashboard":
                return "M3 3h8v8H3z M13 3h8v5h-8z M13 10h8v11h-8z M3 13h8v8H3z";
            case "customers":
            case "employees":
                return "M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8 M2 21v-2a7 7 0 0 1 14 0v2z M17 4a4 4 0 0 1 0 7 M18 14a5 5 0 0 1 4 5v2h-4";
            case "suppliers":
                return "M2 5h12v12H2z M14 9h4l4 4v4h-8z M5 17a2 2 0 1 0 4 0 2 2 0 0 0-4 0 M16 17a2 2 0 1 0 4 0 2 2 0 0 0-4 0";
            case "categories":
                return "M3 4h12l6 8-6 8H3z M8 9a2 2 0 1 0 0-4 2 2 0 0 0 0 4";
            case "products":
            case "inventory":
                return "M3 4h18v16H3z M3 9h18 M8 13h8v4H8z";
            case "purchases":
            case "sales":
                return "M2 3h2l2 13h13l3-9H5 M8 20a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3 M17 20a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3";
            case "repairs":
                return "M14 6a5 5 0 0 0-6 6L3 17a2 2 0 0 0 3 3l5-5a5 5 0 0 0 6-6l-3 3-3-3z M17 3l4 4";
            case "payments":
                return "M3 5h18v14H3z M3 9h18 M7 15h5";
            case "invoices":
                return "M5 2h10l4 4v16H5z M15 2v5h5 M8 11h8 M8 15h8 M8 19h6";
            case "reports":
                return "M3 3h4v18H3z M10 11h4v10h-4z M17 6h4v15h-4z";
            case "settings":
                return "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8 M10 2h4l1 3 3 1 3-1 2 4-2 2v3l2 2-2 4-3-1-3 1-1 3h-4l-1-3-3-1-3 1-2-4 2-2v-3L1 9l2-4 3 1 3-1z";
            case "add":
                return "M10 2h4v8h8v4h-8v8h-4v-8H2v-4h8z";
            case "search":
                return "M10 2a8 8 0 1 0 5 14l5 5 2-2-5-5a8 8 0 0 0-7-12 M10 5a5 5 0 1 1 0 10 5 5 0 0 1 0-10";
            case "edit":
                return "M3 16.5V21h4.5L20 8.5 15.5 4z M14 5.5l4.5 4.5";
            case "remove":
                return "M4 7h16l-1 14H5z M2 4h20v2H2z M9 2h6v2H9z M9 10v8 M15 10v8";
            case "signout":
                return "M10 3H4v18h6v-2H6V5h4z M13 7l5 5-5 5v-3H9v-4h4z M15 3h5v18h-5v-2h3V5h-3z";
            default:
                return "M4 4h16v16H4z";
        }
    }
}
