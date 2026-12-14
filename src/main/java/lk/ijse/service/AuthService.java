package lk.ijse.service;

import lk.ijse.dao.UserDao;
import lk.ijse.model.LoginUser;
import lk.ijse.security.PasswordService;

import java.security.GeneralSecurityException;
import java.sql.SQLException;

public class AuthService {
    private final UserDao userDao = new UserDao();

    public void prepareLoginScreen() throws SQLException {
        userDao.ensureDefaultRoles();
    }

    public boolean isFirstRun() throws SQLException {
        return userDao.countAccounts() == 0;
    }

    public void registerAccount(String name, String nic, String jobTitle,
                                 String roleName, String username, String password)
            throws SQLException, GeneralSecurityException {
        String passwordHash = PasswordService.hashPassword(password);
        userDao.registerAccount(name, nic, jobTitle, roleName, username, passwordHash);
    }

    public void createFirstManager(String name, String nic, String username, String password)
            throws SQLException, GeneralSecurityException {
        String passwordHash = PasswordService.hashPassword(password);
        userDao.createFirstManager(name, nic, username, passwordHash);
    }

    public LoginUser signIn(String username, String password)
            throws SQLException, GeneralSecurityException {
        LoginUser user = userDao.findByUsername(username);
        if (user == null || !user.isAccountActive() || !user.isEmployeeActive()) {
            return null;
        }
        return PasswordService.passwordMatches(password, user.getPasswordHash()) ? user : null;
    }

    public boolean verifyPassword(LoginUser user, String password)
            throws GeneralSecurityException {
        return user != null && PasswordService.passwordMatches(password, user.getPasswordHash());
    }

    public void changePassword(LoginUser user, String currentPassword, String newPassword)
            throws SQLException, GeneralSecurityException {
        if (user == null) {
            throw new IllegalArgumentException("A signed-in account is required.");
        }
        if (!verifyPassword(user, currentPassword)) {
            throw new IllegalArgumentException("The current password is incorrect.");
        }
        String passwordHash = PasswordService.hashPassword(newPassword);
        userDao.updatePassword(user.getEmployeeId(), passwordHash);
        user.setPasswordHash(passwordHash);
    }
}
