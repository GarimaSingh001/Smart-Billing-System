# SuperMart - Smart Billing System

Java console supermarket project for CE4. JDK 21+, MySQL storage via JDBC for invoices, users, products and customers, Admin and Cashier roles.

## Run

Use PowerShell from the project root:

```powershell
powershell -ExecutionPolicy Bypass -File .\run-console.ps1
```

The launcher downloads and verifies the pinned MySQL Connector/J driver on its first run.
The launcher uses local MySQL on 127.0.0.1:3306.
Run `.\setup-mysql.ps1` once with a local MySQL administrator password. It creates
the `supermart` database, grants a restricted application account access and loads
the demo catalog on an empty installation. Repeat runs preserve existing rows.
Use `.\setup-mysql.ps1 -AdminUser <name>` if your administrator is not root.
The setup stores the application login as a Windows-encrypted local credential.
The running application loads all business records directly through JDBC.
For a direct IntelliJ Java configuration, add Connector/J to the module classpath,
set the SUPERMART_MYSQL_USER and SUPERMART_MYSQL_PASSWORD environment variables
locally, and set the VM option
`-Dsupermart.jdbcUrl=jdbc:mysql://127.0.0.1:3306/supermart?sslMode=REQUIRED`.

Demo logins: admin / admin123, cashier / cash123. Credentials are for this prototype.

## Verify MySQL using the JDBC practical

Run this after the first-time setup:

```powershell
powershell -ExecutionPolicy Bypass -File .\run-console.ps1 -CheckDatabase
```

The check connects through Connector/J, verifies the catalog SELECTs, and prints
each invoice number, date and total. Zero rows are valid on a fresh database. See the
[MySQL practical walkthrough](docs/mysql-practical.md) for the Workbench steps
and what to check if MySQL rejects the login.

Run the bounded producer-consumer demonstration without connecting to MySQL:

```powershell
powershell -ExecutionPolicy Bypass -File .\run-console.ps1 -DemoProducerConsumer
```

Product CSV import/export is available under Admin > Manage Products. Import accepts
`product_id,name,category,price,quantity,reorder_level,expiry_date` and validates the
complete file before adding any rows.

The [CE4 evaluation guide](docs/ce4-evaluation-guide.md#non-jdbc-rubric-demonstrations)
includes a sample CSV, expected import/export behavior, and the producer-consumer demo
walkthrough. These demonstrations do not require changing the JDBC setup.
The [member contribution guide](docs/member-contribution-guide.md) maps project examples
to the rubric and gives a short rehearsal checklist.

Admin > Manage Products > Search products by category (JDBC) runs a bound category query
directly against MySQL and maps each result row into a `Product`.
At checkout, customer phone lookup also queries MySQL with a prepared statement and maps
the matching row into a `Customer` before linking the invoice.
If no customer matches, registration inserts a new customer row with a parameterized JDBC
`INSERT`; the associated invoice ID is saved with the catalog on logout or exit.
Cashiers can also update a customer's name or phone from the new Update Customer option;
the update uses a prepared SQL statement and preserves linked invoice IDs.

## Working features

Login/roles, account management, product CRUD/search/sort, stock receipt/low-stock reporting,
cart editing, percentage/fixed discounts, exact decimal billing, cash/simulated UPI,
saved invoices, restart persistence and sales reports.
CE4 adds two Member C classes: BillingSummary (stream-based totals and paged
cashier history) and InvoiceExporter (individual or batch UTF-8 exports).
Cashier options 3, 5 and 6 demonstrate these. Type next to browse older invoices
when more than ten are saved, or enter multiple invoice IDs in option 6.
SessionMonitor uses timed wait and notifyAll to react to activity and logout.
Member C owns invoice storage and checkout. The shared JDBC catalog stores
product, user and customer records. The Admin report reads invoices through BillingService.
Member C has 9 core production types; teammates' classes are retained.

## Tests

Use a JDK on PATH, then run:

```powershell
.\tests\run-billing.ps1
.\tests\run-menu-smoke.ps1 # Requires a freshly seeded local supermart_test_* schema and test credentials
```

The second script uses a separate MySQL test schema and exercises a real application restart.
See [CE4 evaluation guide](docs/ce4-evaluation-guide.md) for rubric mapping, architecture,
exact inputs, expected outputs, test evidence and individual preparation.
See [progress log](docs/member-c-progress.md) for historical milestones.
The earlier [lecture-31 scope](docs/lecture-31-scope.md) is historical; CE4 permits
streams, JDBC and file handling.

## Structure and ownership

src/model: models; src/service: business logic; src/payment: payment/discount contracts;
src/repository: MySQL invoice and catalog persistence; src/ui: menus; src/util: shared helpers; tests: integration checks.
A: users/security/menus. B: products/inventory. C: cart/billing/payments. D: customers/storage/reports.
The original inventory service integration is shared work, not part of C's 9 core types.

Business records live in MySQL. Exports go to exports/ and are not committed.

## Prototype limits

UPI and tax rates are demonstrations; no real payment gateway. Invoices are saved immediately. Catalog changes are saved together in a transaction at logout or exit. These writes are separate. SHA-256 credential storage is prototype-only.
Evaluation readiness
also requires each member's personal contribution, understanding and live rehearsal.
