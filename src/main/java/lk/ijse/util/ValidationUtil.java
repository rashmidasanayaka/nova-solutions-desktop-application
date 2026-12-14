package lk.ijse.util;

import javafx.scene.control.TextInputControl;

import java.math.BigDecimal;
import java.util.regex.Pattern;

public final class ValidationUtil {
    private static final Pattern NAME_PATTERN =
            Pattern.compile("^[\\p{L}][\\p{L} .'-]{0,99}$");
    private static final Pattern NIC_PATTERN =
            Pattern.compile("^(\\d{9}[VvXx]|\\d{12})$");
    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9._-]{3,30}$");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^[+()0-9][+()0-9 -]{5,19}$");
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PRODUCT_CODE_PATTERN =
            Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._/-]{0,29}$");
    private static final Pattern MONEY_PATTERN =
            Pattern.compile("^\\d+(?:\\.\\d{1,2})?$");
    private static final String ERROR_STYLE = "invalid-input";

    private ValidationUtil() {
    }

    public static boolean isNotEmpty(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public static boolean isValidName(String value) {
        return value != null && NAME_PATTERN.matcher(value.trim()).matches();
    }

    /** Accepts Sri Lankan NIC formats: 9 digits plus V/X, or 12 digits. */
    public static boolean isValidNic(String value) {
        return value != null && NIC_PATTERN.matcher(value.trim()).matches();
    }

    public static boolean isValidUsername(String value) {
        return value != null && USERNAME_PATTERN.matcher(value.trim()).matches();
    }

    public static boolean isValidPassword(String value) {
        return value != null && value.length() >= 8 && value.length() <= 128;
    }

    public static boolean passwordsMatch(String password, String confirmation) {
        return password != null && password.equals(confirmation);
    }

    public static boolean isValidPhone(String value) {
        return value != null && PHONE_PATTERN.matcher(value.trim()).matches();
    }

    public static boolean isValidEmail(String value) {
        return value != null && EMAIL_PATTERN.matcher(value.trim()).matches();
    }

    public static boolean isValidProductCode(String value) {
        return value != null && PRODUCT_CODE_PATTERN.matcher(value.trim()).matches();
    }

    public static boolean isValidText(String value, int minimumLength, int maximumLength) {
        if (value == null) {
            return false;
        }
        String cleanedValue = value.trim();
        return cleanedValue.length() >= minimumLength
                && cleanedValue.length() <= maximumLength
                && cleanedValue.chars().noneMatch(Character::isISOControl);
    }

    public static boolean isValidSearchText(String value) {
        return value != null && value.trim().length() <= 100
                && value.chars().noneMatch(Character::isISOControl);
    }

    public static boolean isValidNonNegativeMoney(String value) {
        try {
            return value != null && MONEY_PATTERN.matcher(value.trim()).matches()
                    && new BigDecimal(value.trim()).signum() >= 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    public static boolean isValidNonNegativeWholeNumber(String value) {
        try {
            return value != null && Integer.parseInt(value.trim()) >= 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    public static void showError(TextInputControl field, String message) {
        if (!field.getStyleClass().contains(ERROR_STYLE)) {
            field.getStyleClass().add(ERROR_STYLE);
        }
        field.setTooltip(new javafx.scene.control.Tooltip(message));
    }

    public static void clearError(TextInputControl field) {
        field.getStyleClass().remove(ERROR_STYLE);
        field.setTooltip(null);
    }

    public static void clearErrors(TextInputControl... fields) {
        for (TextInputControl field : fields) {
            clearError(field);
        }
    }
}
