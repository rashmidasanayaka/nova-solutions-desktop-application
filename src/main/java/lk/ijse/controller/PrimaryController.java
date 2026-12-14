package lk.ijse.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.scene.layout.VBox;
import lk.ijse.App;
import lk.ijse.model.LoginUser;
import lk.ijse.model.MasterDataType;
import lk.ijse.security.RolePermissions;
import lk.ijse.util.IconUtil;

/** Controls navigation and the shared app window. */
public class PrimaryController {
    @FXML private VBox navigationMenu;
    @FXML private VBox dashboardPage;
    @FXML private DashboardController dashboardContentController;
    @FXML private VBox placeholderPage;
    @FXML private VBox masterDataPage;
    @FXML private MasterDataController masterDataContentController;
    @FXML private VBox inventoryPage;
    @FXML private InventoryController inventoryContentController;
    @FXML private VBox purchasesPage;
    @FXML private PurchaseController purchasesContentController;
    @FXML private VBox salesPage;
    @FXML private SalesController salesContentController;
    @FXML private VBox repairsPage;
    @FXML private RepairsController repairsContentController;
    @FXML private VBox paymentsPage;
    @FXML private PaymentsController paymentsContentController;
    @FXML private VBox invoicesPage;
    @FXML private InvoicesController invoicesContentController;
    @FXML private VBox notificationsPage;
    @FXML private NotificationsController notificationsContentController;
    @FXML private VBox reportsPage;
    @FXML private ReportsController reportsContentController;
    @FXML private VBox settingsPage;
    @FXML private SettingsController settingsContentController;
    @FXML private Button dashboardButton;
    @FXML private Label pageTitle;
    @FXML private Label pageSubtitle;
    @FXML private Label placeholderTitle;
    @FXML private Label placeholderMessage;
    @FXML private Label accountNameLabel;
    @FXML private Label accountRoleLabel;
    @FXML private ImageView headerProfileImage;
    @FXML private Button signOutButton;
    @FXML private Button newRepairButton;
    @FXML private Button quickSaleButton;
    private LoginUser currentUser;

    @FXML
    private void initialize() {
        dashboardButton.getStyleClass().add("active");
        for (Node node : navigationMenu.getChildren()) {
            if (node instanceof Button) {
                Button button = (Button) node;
                button.setGraphic(IconUtil.createForSection(button.getText()));
            }
        }
        signOutButton.setGraphic(IconUtil.create("signout"));
        newRepairButton.setGraphic(IconUtil.create("repairs"));
        quickSaleButton.setGraphic(IconUtil.create("sales"));
    }

    public void setCurrentUser(LoginUser user) {
        currentUser = user;
        accountNameLabel.setText(user.getEmployeeName());
        accountRoleLabel.setText(user.getRoleName());
        settingsContentController.setCurrentUser(user);
        settingsContentController.setProfileChanged(this::refreshHeaderProfile);
        refreshHeaderProfile();
        masterDataContentController.setCurrentUser(user);
        inventoryContentController.setCurrentUser(user);
        purchasesContentController.setCurrentUser(user);
        salesContentController.setCurrentUser(user);
        repairsContentController.setCurrentUser(user);
        paymentsContentController.setCurrentUser(user);
        dashboardContentController.loadDashboard();

        for (Node node : navigationMenu.getChildren()) {
            if (node instanceof Button) {
                Button button = (Button) node;
                boolean canOpen = RolePermissions.canOpen(user.getRoleName(), button.getText());
                button.setVisible(canOpen);
                button.setManaged(canOpen);
            }
        }
        dashboardButton.getStyleClass().add("active");
        quickSaleButton.setDisable(!RolePermissions.canOpen(user.getRoleName(), "Sales"));
        newRepairButton.setDisable(!RolePermissions.canOpen(user.getRoleName(), "Repairs"));
    }
    private void refreshHeaderProfile() {
        if (headerProfileImage == null || currentUser == null) return;
        headerProfileImage.setImage(null);
        Path directory = Path.of(System.getProperty("user.dir"), "profiles");
        for (String extension : new String[]{"png", "jpg", "jpeg"}) {
            Path path = directory.resolve(currentUser.getEmployeeId() + "." + extension);
            if (Files.isRegularFile(path)) { headerProfileImage.setImage(new Image(path.toUri().toString(), 38, 38, true, true)); break; }
        }
    }

    @FXML
    private void openPage(ActionEvent event) {
        Button selectedButton = (Button) event.getSource();
        String sectionName = selectedButton.getText();
        boolean dashboardSelected = "Dashboard".equals(sectionName);
        boolean inventorySelected = "Inventory".equals(sectionName);
        boolean purchasesSelected = "Purchases".equals(sectionName);
        boolean salesSelected = "Sales".equals(sectionName);
        boolean repairsSelected = "Repairs".equals(sectionName);
        boolean paymentsSelected = "Payments".equals(sectionName);
        boolean invoicesSelected = "Invoices".equals(sectionName);
        boolean notificationsSelected = "Notifications".equals(sectionName);
        boolean reportsSelected = "Reports".equals(sectionName);
        boolean settingsSelected = "Settings".equals(sectionName);
        MasterDataType masterDataType = MasterDataType.fromSectionName(sectionName);

        for (Node node : navigationMenu.getChildren()) {
            if (node instanceof Button) {
                node.getStyleClass().remove("active");
            }
        }
        selectedButton.getStyleClass().add("active");

        dashboardPage.setVisible(dashboardSelected);
        dashboardPage.setManaged(dashboardSelected);
        masterDataPage.setVisible(masterDataType != null);
        masterDataPage.setManaged(masterDataType != null);
        inventoryPage.setVisible(inventorySelected);
        inventoryPage.setManaged(inventorySelected);
        purchasesPage.setVisible(purchasesSelected);
        purchasesPage.setManaged(purchasesSelected);
        salesPage.setVisible(salesSelected);
        salesPage.setManaged(salesSelected);
        repairsPage.setVisible(repairsSelected);
        repairsPage.setManaged(repairsSelected);
        boolean showPlaceholder = !dashboardSelected && !inventorySelected && !purchasesSelected
                && !salesSelected && !repairsSelected && !paymentsSelected && !invoicesSelected
                && masterDataType == null;
        paymentsPage.setVisible(paymentsSelected);
        paymentsPage.setManaged(paymentsSelected);
        invoicesPage.setVisible(invoicesSelected);
        invoicesPage.setManaged(invoicesSelected);
        notificationsPage.setVisible(notificationsSelected);
        notificationsPage.setManaged(notificationsSelected);
        reportsPage.setVisible(reportsSelected);
        reportsPage.setManaged(reportsSelected);
        settingsPage.setVisible(settingsSelected);
        settingsPage.setManaged(settingsSelected);
        showPlaceholder = showPlaceholder && !notificationsSelected && !reportsSelected && !settingsSelected;
        placeholderPage.setVisible(showPlaceholder);
        placeholderPage.setManaged(showPlaceholder);

        if (dashboardSelected) {
            dashboardContentController.loadDashboard();
            pageTitle.setText("Dashboard Overview");
            pageSubtitle.setText("Shop activity and quick links");
        } else if (masterDataType != null) {
            pageTitle.setText(sectionName);
            pageSubtitle.setText("Manage and organize shop records");
            masterDataContentController.showType(masterDataType);
        } else if (inventorySelected) {
            pageTitle.setText("Inventory");
            pageSubtitle.setText("Track stock levels and identify products that need reordering");
            inventoryContentController.showInventory();
        } else if (purchasesSelected) {
            pageTitle.setText("Purchases");
            pageSubtitle.setText("Record supplier deliveries and update inventory");
            purchasesContentController.showPurchases();
        } else if (salesSelected) {
            pageTitle.setText("Sales");
            pageSubtitle.setText("Record product sales and issue invoices");
            salesContentController.showSales();
        } else if (repairsSelected) {
            pageTitle.setText("Repairs");
            pageSubtitle.setText("Track customer devices from intake through handover");
            repairsContentController.showRepairs();
        } else if (paymentsSelected) {
            pageTitle.setText("Payments");
            pageSubtitle.setText("Record and track payments for sales and repairs");
            paymentsContentController.showPayments();
        } else if (invoicesSelected) {
            pageTitle.setText("Invoices");
            pageSubtitle.setText("Review the invoices created from completed sales");
            invoicesContentController.showInvoices();
        } else if (notificationsSelected) {
            pageTitle.setText("Notifications");
            pageSubtitle.setText("Review queued repair and payment emails");
            notificationsContentController.showNotifications();
        } else if (reportsSelected) {
            pageTitle.setText("Reports");
            pageSubtitle.setText("Review and export business reports");
            reportsContentController.showReports();
        } else if (settingsSelected) {
            pageTitle.setText("Settings");
            pageSubtitle.setText("Manage account details, profile, and password");
            settingsContentController.refreshSettings();
        } else {
            pageTitle.setText(sectionName);
            pageSubtitle.setText("Open a section from the navigation menu.");
            placeholderTitle.setText(sectionName);
            placeholderMessage.setText("This section is not available for the current account.");
        }
    }

    @FXML
    private void openQuickSale() {
        openNavigationSection("Sales");
    }

    @FXML
    private void openNewRepair() {
        openNavigationSection("Repairs");
    }

    private void openNavigationSection(String sectionName) {
        if (currentUser == null || !RolePermissions.canOpen(currentUser.getRoleName(), sectionName)) {
            return;
        }
        for (Node node : navigationMenu.getChildren()) {
            if (node instanceof Button && sectionName.equals(((Button) node).getText())) {
                openPage(new ActionEvent(node, null));
                return;
            }
        }
    }

    @FXML
    private void signOut() {
        try {
            App.showLogin();
        } catch (java.io.IOException exception) {
            pageSubtitle.setText("Could not return to the sign-in screen.");
        }
    }
}
