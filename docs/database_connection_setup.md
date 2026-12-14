# Connect the Java application to MySQL

The database URL, username, and password are configured as constants in `src/main/java/lk/ijse/db/Database.java`. Update those values to match the local MySQL installation before starting the application.

## 1. Create a dedicated application user

Run these statements in MySQL Workbench, replacing the example password with a strong password you choose:

```sql
CREATE USER 'nova_app'@'localhost' IDENTIFIED BY 'replace_with_a_strong_password';
GRANT SELECT, INSERT, UPDATE, DELETE ON nova_mobile_solutions.* TO 'nova_app'@'localhost';
```

Use your own MySQL administrator account for these statements, then set the username and password constants in `Database.java` to `nova_app` and the password you chose. Keep in mind that hard-coded credentials are visible in source code and should not be used for production deployments.

## 2. Start the app

Run the JavaFX application with `./run.sh` or `mvn javafx:run`. The shared connection helper is `lk.ijse.db.Database.getConnection()`. Call it from a DAO or service, and close each connection with try-with-resources:

```java
try (Connection connection = Database.getConnection()) {
    // Execute a prepared statement here.
}
```

If the connection fails, check that the MySQL server is running, the schema exists, the account has the listed privileges, and the URL points to the correct host and port.
