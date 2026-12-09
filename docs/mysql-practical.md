# SuperMart JDBC practical

Based on the supplied JDBC Setup Guide. The project uses its existing IntelliJ
module with Connector/J in lib/ and on the runtime classpath.

1. In MySQL Workbench, open your existing local MySQL connection. The laptop's
   MySQL80 service listens on 127.0.0.1:3306.
2. Open database/mysql-schema.sql using File > Open SQL Script, then run the
   script. It creates the supermart database and its invoice and catalog tables. The setup launcher
   also runs this SQL automatically if you prefer to do everything in one step.
3. Double-click Setup MySQL.cmd in the IntelliJ project folder or run
   powershell -ExecutionPolicy Bypass -File .\setup-mysql.ps1 in a terminal.
   Enter the local MySQL administrator password in the prompt. The setup creates
   the restricted application account and keeps its credential local to Windows.
4. Run powershell -ExecutionPolicy Bypass -File .\run-console.ps1 -CheckDatabase.
   Look for Connected to MySQL. Invoice SELECT succeeded. The next lines show
   the catalog counts, the number of invoices and their invoice number, date and total.
5. Run the same launcher without -CheckDatabase for the cashier menu. Make a
   sale, then run the check again and look for its invoice number.

In Workbench you can verify the same records:

```sql
USE supermart;
SHOW TABLES;
SELECT invoice_no FROM invoices ORDER BY invoice_no;
SELECT product_id, name, quantity FROM products ORDER BY product_id;
```

Main selects the configured repository. JdbcBillRepository uses
DriverManager.getConnection, a prepared SELECT, ResultSet.next/getString and
try-with-resources. The cashier checkout uses a parameterized INSERT.
The database check uses the real invoice query, so it verifies the classpath,
authentication, schema, and row mapping together.

If setup says Access denied, check which administrator account works in
Workbench and pass its username with -AdminUser if it differs from root.
If the connection is refused, check the MySQL80 service. If Java cannot find
the driver, start through the PowerShell launcher, which loads Connector/J.
