# Sign-in and user roles

## First time you start the app

1. Make sure the MySQL server is running and the app's database environment variables are set. See `database_connection_setup.md`.
2. Start the application. If the database has no user accounts, choose **Set up the first manager account**.
3. Enter the manager's name, NIC, username, and a password of at least 8 characters.
4. Sign in with the username and password you just created.

The app adds the standard role rows when the sign-in screen opens. The new manager record and login account are saved together. The password is stored as a salted PBKDF2 hash, not as readable text.

## Roles

The first manager can open every section. Other roles see the sections related to their work:

- Sales Employee: dashboard, customers, products, sales, payments, and invoices.
- Inventory Assistant: dashboard, suppliers, categories, products, inventory, purchases, and reports.
- Repair Technician: dashboard, customers, and repairs.
- Cashier: dashboard, customers, sales, payments, and invoices.
- System Operator: dashboard, employees, and settings.

Employee login creation will be connected to the employee management screen in its implementation step. Until then, first-run setup creates only the manager account. The sidebar role filter is the first access-control layer; each later feature will also check permissions before changing database records.
