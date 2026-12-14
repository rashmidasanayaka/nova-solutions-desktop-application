package lk.ijse.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import lk.ijse.model.LoginUser;
import lk.ijse.App;
import lk.ijse.service.AuthService;
import lk.ijse.util.ValidationUtil;

import java.sql.SQLException;

/** Handles sign-in and the one-time setup of the first manager account. */
public class LoginController {
    private final AuthService authService = new AuthService();

    @FXML private VBox loginForm;
    @FXML private VBox firstManagerForm;
    @FXML private VBox registrationForm;
    @FXML private TextField loginUsernameField;
    @FXML private PasswordField loginPasswordField;
    @FXML private TextField loginPasswordVisibleField;
    @FXML private CheckBox showLoginPasswordCheck;
    @FXML private TextField managerNameField;
    @FXML private TextField managerNicField;
    @FXML private TextField newUsernameField;
    @FXML private PasswordField newPasswordField;
    @FXML private TextField newPasswordVisibleField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private TextField confirmPasswordVisibleField;
    @FXML private CheckBox showSetupPasswordsCheck;
    @FXML private TextField registerNameField;
    @FXML private TextField registerNicField;
    @FXML private TextField registerJobTitleField;
    @FXML private ComboBox<String> registerRoleField;
    @FXML private TextField registerUsernameField;
    @FXML private PasswordField registerPasswordField;
    @FXML private TextField registerPasswordVisibleField;
    @FXML private PasswordField registerConfirmPasswordField;
    @FXML private TextField registerConfirmPasswordVisibleField;
    @FXML private CheckBox showRegisterPasswordsCheck;
    @FXML private Button loginButton;
    @FXML private Button firstManagerButton;
    @FXML private Label messageLabel;

    @FXML
    private void initialize() {
        bindPasswordFields();
        watchFields();
        try {
            authService.prepareLoginScreen();
            boolean noAccountsYet = authService.isFirstRun();
            firstManagerButton.setVisible(noAccountsYet);
            firstManagerButton.setManaged(noAccountsYet);
        } catch (SQLException | IllegalStateException exception) {
            loginButton.setDisable(true);
            messageLabel.setText(
                    "Could not connect to the database. Check that MySQL is running "
                        + "and the database settings in Database.java are correct.");
        }
    }

    private void bindPasswordFields() {
        loginPasswordVisibleField.textProperty().bindBidirectional(loginPasswordField.textProperty());
        newPasswordVisibleField.textProperty().bindBidirectional(newPasswordField.textProperty());
        confirmPasswordVisibleField.textProperty().bindBidirectional(confirmPasswordField.textProperty());
        registerPasswordVisibleField.textProperty().bindBidirectional(registerPasswordField.textProperty());
        registerConfirmPasswordVisibleField.textProperty().bindBidirectional(registerConfirmPasswordField.textProperty());
    }

    private void watchFields() {
        TextField[] fields = {loginUsernameField, loginPasswordField, managerNameField,
                loginPasswordVisibleField, managerNicField, newUsernameField,
                newPasswordField, newPasswordVisibleField, confirmPasswordField,
                confirmPasswordVisibleField, registerNameField, registerNicField,
                registerJobTitleField, registerUsernameField, registerPasswordField,
                registerPasswordVisibleField, registerConfirmPasswordField,
                registerConfirmPasswordVisibleField};
        for (TextField field : fields) {
            field.textProperty().addListener((observable, oldValue, newValue) -> {
                ValidationUtil.clearError(field);
                messageLabel.setText("");
            });
        }
    }

    @FXML
    private void signIn() {
        String username = loginUsernameField.getText().trim();
        String password = loginPasswordField.getText();
        ValidationUtil.clearErrors(loginUsernameField, loginPasswordField,
                loginPasswordVisibleField);
        if (!ValidationUtil.isNotEmpty(username)) {
            showFieldError(loginUsernameField, "Enter your username.");
            return;
        }
        if (!ValidationUtil.isValidUsername(username)) {
            showFieldError(loginUsernameField,
                    "Enter a username using 3-30 letters, numbers, dots, dashes, or underscores.");
            return;
        }
        if (!ValidationUtil.isNotEmpty(password)) {
            showFieldError(showLoginPasswordCheck.isSelected()
                    ? loginPasswordVisibleField : loginPasswordField, "Enter your password.");
            return;
        }

        try {
            LoginUser user = authService.signIn(username, password);
            if (user == null) {
                messageLabel.setText("Username or password is incorrect, or the account is inactive.");
                return;
            }

            boolean opened = App.showDashboard(user);
            if (!opened) {
                messageLabel.setText("Could not open the dashboard. Check the primary screen FXML.");
            }
        } catch (SQLException | java.security.GeneralSecurityException | IllegalStateException exception) {
            messageLabel.setText("Sign-in failed. Check the database connection and try again.");
        }
    }

    @FXML
    private void toggleLoginPassword() {
        boolean showPassword = showLoginPasswordCheck.isSelected();
        loginPasswordField.setVisible(!showPassword);
        loginPasswordField.setManaged(!showPassword);
        loginPasswordVisibleField.setVisible(showPassword);
        loginPasswordVisibleField.setManaged(showPassword);
    }

    @FXML
    private void toggleRegisterPasswords() {
        boolean showPasswords = showRegisterPasswordsCheck.isSelected();
        setPasswordVisible(registerPasswordField, registerPasswordVisibleField, showPasswords);
        setPasswordVisible(registerConfirmPasswordField, registerConfirmPasswordVisibleField, showPasswords);
    }

    @FXML
    private void toggleSetupPasswords() {
        boolean showPasswords = showSetupPasswordsCheck.isSelected();
        setPasswordVisible(newPasswordField, newPasswordVisibleField, showPasswords);
        setPasswordVisible(confirmPasswordField, confirmPasswordVisibleField, showPasswords);
    }

    private void setPasswordVisible(PasswordField hiddenField, TextField visibleField,
                                   boolean showPassword) {
        hiddenField.setVisible(!showPassword);
        hiddenField.setManaged(!showPassword);
        visibleField.setVisible(showPassword);
        visibleField.setManaged(showPassword);
    }

    private void showFieldError(TextField field, String message) {
        ValidationUtil.showError(field, message);
        messageLabel.setText(message);
        field.requestFocus();
    }

    @FXML
    private void showFirstManagerForm() {
        messageLabel.setText("");
        loginForm.setVisible(false);
        loginForm.setManaged(false);
        firstManagerForm.setVisible(true);
        firstManagerForm.setManaged(true);
    }

    @FXML
    private void showRegistrationForm() {
        messageLabel.setText("");
        loginForm.setVisible(false);
        loginForm.setManaged(false);
        registrationForm.setVisible(true);
        registrationForm.setManaged(true);
    }

    @FXML
    private void showLoginForm() {
        messageLabel.setText("");
        firstManagerForm.setVisible(false);
        firstManagerForm.setManaged(false);
        registrationForm.setVisible(false);
        registrationForm.setManaged(false);
        loginForm.setVisible(true);
        loginForm.setManaged(true);
    }

    @FXML
    private void registerAccount() {
        String name = registerNameField.getText().trim();
        String nic = registerNicField.getText().trim();
        String jobTitle = registerJobTitleField.getText().trim();
        String roleName = registerRoleField.getValue();
        String username = registerUsernameField.getText().trim();
        String password = registerPasswordField.getText();
        String confirmedPassword = registerConfirmPasswordField.getText();

        ValidationUtil.clearErrors(registerNameField, registerNicField, registerJobTitleField,
                registerUsernameField, registerPasswordField, registerPasswordVisibleField,
                registerConfirmPasswordField, registerConfirmPasswordVisibleField);
        if (!ValidationUtil.isValidName(name)) {
            showFieldError(registerNameField, "Enter a name using letters, spaces, apostrophes, or hyphens.");
            return;
        }
        if (!ValidationUtil.isValidNic(nic)) {
            showFieldError(registerNicField, "Enter a valid NIC: 9 digits and V/X, or 12 digits.");
            return;
        }
        if (!ValidationUtil.isValidText(jobTitle, 2, 60)) {
            showFieldError(registerJobTitleField, "Enter a job title between 2 and 60 characters.");
            return;
        }
        if (roleName == null) {
            messageLabel.setText("Select a role.");
            registerRoleField.requestFocus();
            return;
        }
        if (!ValidationUtil.isValidUsername(username)) {
            showFieldError(registerUsernameField,
                    "Use 3-30 letters, numbers, dots, dashes, or underscores for the username.");
            return;
        }
        if (!ValidationUtil.isValidPassword(password)) {
            showFieldError(showRegisterPasswordsCheck.isSelected()
                            ? registerPasswordVisibleField : registerPasswordField,
                    "Choose a password between 8 and 128 characters.");
            return;
        }
        if (!ValidationUtil.passwordsMatch(password, confirmedPassword)) {
            showFieldError(showRegisterPasswordsCheck.isSelected()
                            ? registerConfirmPasswordVisibleField : registerConfirmPasswordField,
                    "The passwords do not match.");
            return;
        }

        try {
            authService.registerAccount(name, nic, jobTitle, roleName, username, password);
            loginUsernameField.setText(username);
            registerPasswordField.clear();
            registerConfirmPasswordField.clear();
            showLoginForm();
            messageLabel.setText("Account registered. Sign in with your new details.");
        } catch (SQLException | java.security.GeneralSecurityException | IllegalStateException exception) {
            if (exception instanceof SQLException
                    && ((SQLException) exception).getErrorCode() == 1062) {
                messageLabel.setText("That NIC or username is already in use.");
            } else {
                messageLabel.setText("The account could not be registered. Check the details and database.");
            }
        }
    }

    @FXML
    private void createFirstManager() {
        String name = managerNameField.getText().trim();
        String nic = managerNicField.getText().trim();
        String username = newUsernameField.getText().trim();
        String password = newPasswordField.getText();
        String confirmedPassword = confirmPasswordField.getText();

        ValidationUtil.clearErrors(managerNameField, managerNicField, newUsernameField,
                newPasswordField, newPasswordVisibleField,
                confirmPasswordField, confirmPasswordVisibleField);
        if (!ValidationUtil.isValidName(name)) {
            showFieldError(managerNameField, "Enter a name using letters, spaces, apostrophes, or hyphens.");
            return;
        }
        if (!ValidationUtil.isValidNic(nic)) {
            showFieldError(managerNicField, "Enter a valid NIC: 9 digits and V/X, or 12 digits.");
            return;
        }
        if (!ValidationUtil.isValidUsername(username)) {
            showFieldError(newUsernameField,
                    "Use 3-30 letters, numbers, dots, dashes, or underscores for the username.");
            return;
        }
        if (!ValidationUtil.isValidPassword(password)) {
            String message = ValidationUtil.isNotEmpty(password)
                    ? "Choose a password between 8 and 128 characters."
                    : "Enter a password.";
            showFieldError(showSetupPasswordsCheck.isSelected()
                            ? newPasswordVisibleField : newPasswordField, message);
            return;
        }
        if (!ValidationUtil.passwordsMatch(password, confirmedPassword)) {
            showFieldError(showSetupPasswordsCheck.isSelected()
                            ? confirmPasswordVisibleField : confirmPasswordField,
                    "The passwords do not match.");
            return;
        }

        try {
            authService.createFirstManager(name, nic, username, password);
            loginUsernameField.setText(username);
            loginPasswordField.clear();
            newPasswordField.clear();
            confirmPasswordField.clear();
            showLoginForm();
            firstManagerButton.setVisible(false);
            firstManagerButton.setManaged(false);
            messageLabel.setText("Manager account created. Sign in with your new details.");
        } catch (SQLException | java.security.GeneralSecurityException | IllegalStateException exception) {
            if (exception instanceof SQLException
                    && ((SQLException) exception).getErrorCode() == 1062) {
                messageLabel.setText("That NIC or username is already in use.");
            } else {
                messageLabel.setText("The account could not be created. Check the details and database.");
            }
        }
    }
}
