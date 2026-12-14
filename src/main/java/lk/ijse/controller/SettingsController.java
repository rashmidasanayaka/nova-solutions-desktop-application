package lk.ijse.controller;

import javafx.fxml.FXML;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import lk.ijse.App;
import lk.ijse.model.LoginUser;
import lk.ijse.service.AuthService;
import lk.ijse.util.ValidationUtil;
import lk.ijse.view.AppAlert;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.sql.SQLException;
import java.util.Locale;

/** Displays signed-in account details and provides a secure password update action. */
public class SettingsController {
    private final AuthService authService = new AuthService();
    private LoginUser currentUser;

    @FXML private Label accountNameLabel;
    @FXML private Label accountUsernameLabel;
    @FXML private Label accountRoleLabel;
    @FXML private Label accountEmployeeIdLabel;
    @FXML private Label accountStatusLabel;
    @FXML private ImageView profileImageView;
    @FXML private VBox accessSummary;
    private Runnable profileChanged = () -> {};
    void setProfileChanged(Runnable callback) { profileChanged = callback == null ? () -> {} : callback; }

    public void refreshSettings() {
        if (currentUser != null) {
            setCurrentUser(currentUser);
        }
    }

    void setCurrentUser(LoginUser user) {
        currentUser = user;
        accountNameLabel.setText(user.getEmployeeName());
        accountUsernameLabel.setText(user.getUsername());
        accountRoleLabel.setText(user.getRoleName());
        accountEmployeeIdLabel.setText(String.valueOf(user.getEmployeeId()));
        accountStatusLabel.setText(user.isAccountActive() && user.isEmployeeActive()
                ? "Active" : "Inactive");
        accessSummary.getChildren().clear();
        Label access = new Label("Your menu access follows the " + user.getRoleName() + " role.");
        access.getStyleClass().add("small-muted");
        accessSummary.getChildren().add(access);
        loadProfileImage();
    }

    @FXML
    private void uploadProfileImage() {
        if (currentUser == null) return;

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose profile image");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "Profile images", "*.png", "*.jpg", "*.jpeg"));
        File selectedFile = chooser.showOpenDialog(accountNameLabel.getScene().getWindow());
        if (selectedFile == null) return;

        String fileName = selectedFile.getName().toLowerCase(Locale.ROOT);
        String extension;
        if (fileName.endsWith(".png")) extension = "png";
        else if (fileName.endsWith(".jpg") || fileName.endsWith(".jpeg")) extension = "jpg";
        else {
            AppAlert.show(accountNameLabel.getScene().getWindow(), "Unsupported image",
                    "Choose a PNG, JPG, or JPEG image.", "warning");
            return;
        }

        if (selectedFile.length() > 5 * 1024 * 1024) {
            AppAlert.show(accountNameLabel.getScene().getWindow(), "Image too large",
                    "Choose an image smaller than 5 MB.", "warning");
            return;
        }

        try {
            Path profileDirectory = Path.of(System.getProperty("user.dir"), "profiles");
            Files.createDirectories(profileDirectory);
            Path target = profileDirectory.resolve(currentUser.getEmployeeId() + "." + extension);

            for (String oldExtension : new String[]{"png", "jpg", "jpeg"}) {
                Path oldFile = profileDirectory.resolve(currentUser.getEmployeeId() + "." + oldExtension);
                if (!oldFile.equals(target)) Files.deleteIfExists(oldFile);
            }

            Files.copy(selectedFile.toPath(), target, StandardCopyOption.REPLACE_EXISTING);
            profileImageView.setImage(new Image(target.toUri().toString(), 160, 160, true, true));
            profileChanged.run();
            AppAlert.show(accountNameLabel.getScene().getWindow(), "Profile image updated",
                    "Your profile image was saved successfully.", "success");
        } catch (IOException | IllegalArgumentException exception) {
            AppAlert.show(accountNameLabel.getScene().getWindow(), "Upload failed",
                    "The profile image could not be saved. Choose another image.", "error");
        }
    }

    @FXML private void removeProfileImage() {
        if (currentUser == null) return;
        Path directory = Path.of(System.getProperty("user.dir"), "profiles");
        try {
            for (String extension : new String[]{"png", "jpg", "jpeg"})
                Files.deleteIfExists(directory.resolve(currentUser.getEmployeeId() + "." + extension));
            profileImageView.setImage(null);
            profileChanged.run();
        } catch (IOException exception) {
            AppAlert.show(accountNameLabel.getScene().getWindow(), "Could not remove photo", "Try again.", "error");
        }
    }

    private void loadProfileImage() {
        if (profileImageView == null || currentUser == null) return;
        profileImageView.setImage(null);
        Path profileDirectory = Path.of(System.getProperty("user.dir"), "profiles");
        for (String extension : new String[]{"png", "jpg", "jpeg"}) {
            Path imagePath = profileDirectory.resolve(currentUser.getEmployeeId() + "." + extension);
            if (Files.isRegularFile(imagePath)) {
                profileImageView.setImage(new Image(imagePath.toUri().toString(), 160, 160, true, true));
                return;
            }
        }
    }

    @FXML
    private void updatePassword() {
        if (currentUser == null) return;

        Dialog<String[]> dialog = new Dialog<>();
        dialog.setTitle("Update password");
        dialog.setHeaderText("Change your signed-in account password");
        dialog.initOwner(accountNameLabel.getScene().getWindow());
        ButtonType updateType = new ButtonType("Update password", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane();
        pane.getButtonTypes().addAll(updateType, ButtonType.CANCEL);
        pane.setPrefWidth(460);
        String stylesheet = App.class.getResource("styles.css").toExternalForm();
        if (!pane.getStylesheets().contains(stylesheet)) pane.getStylesheets().add(stylesheet);

        PasswordField currentPassword = new PasswordField();
        PasswordField newPassword = new PasswordField();
        PasswordField confirmPassword = new PasswordField();
        for (PasswordField field : new PasswordField[]{currentPassword, newPassword, confirmPassword}) {
            field.getStyleClass().add("text-input");
        }
        currentPassword.setPromptText("Current password");
        newPassword.setPromptText("New password (8-128 characters)");
        confirmPassword.setPromptText("Confirm new password");

        Label error = new Label();
        error.getStyleClass().add("dialog-error");
        VBox content = new VBox(10,
                new Label("Current password"), currentPassword,
                new Label("New password"), newPassword,
                new Label("Confirm password"), confirmPassword, error);
        content.setPadding(new javafx.geometry.Insets(10));
        pane.setContent(content);

        dialog.setResultConverter(button -> button == updateType
                ? new String[]{currentPassword.getText(), newPassword.getText(), confirmPassword.getText()}
                : null);

        String[] values = dialog.showAndWait().orElse(null);
        if (values == null) return;

        if (!ValidationUtil.isValidPassword(values[1])) {
            AppAlert.show(accountNameLabel.getScene().getWindow(), "Invalid password",
                    "The new password must contain 8 to 128 characters.", "warning");
            return;
        }
        if (!ValidationUtil.passwordsMatch(values[1], values[2])) {
            AppAlert.show(accountNameLabel.getScene().getWindow(), "Passwords do not match",
                    "Enter the same new password in both fields.", "warning");
            return;
        }

        try {
            authService.changePassword(currentUser, values[0], values[1]);
            AppAlert.show(accountNameLabel.getScene().getWindow(), "Password updated",
                    "Your sign-in password was changed successfully.", "success");
        } catch (IllegalArgumentException exception) {
            AppAlert.show(accountNameLabel.getScene().getWindow(), "Password not accepted",
                    exception.getMessage(), "error");
        } catch (SQLException | GeneralSecurityException exception) {
            AppAlert.show(accountNameLabel.getScene().getWindow(), "Password update failed",
                    "The password could not be changed. Please try again.", "error");
        }
    }
}
