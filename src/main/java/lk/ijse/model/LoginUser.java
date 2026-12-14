package lk.ijse.model;

/** The employee details needed after a successful sign-in. */
public class LoginUser {
    private final String employeeName;
    private final String username;
    private final int employeeId;
    private final String roleName;
    private final boolean accountActive;
    private final boolean employeeActive;
    private String passwordHash;

    public LoginUser(int employeeId, String employeeName, String username, String roleName, boolean accountActive,
                     boolean employeeActive, String passwordHash) {
        this.employeeId = employeeId;
        this.employeeName = employeeName;
        this.username = username;
        this.roleName = roleName;
        this.accountActive = accountActive;
        this.employeeActive = employeeActive;
        this.passwordHash = passwordHash;
    }

    public int getEmployeeId() {
        return employeeId;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public String getUsername() {
        return username;
    }

    public String getRoleName() {
        return roleName;
    }

    public boolean isAccountActive() {
        return accountActive;
    }

    public boolean isEmployeeActive() {
        return employeeActive;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }
}
