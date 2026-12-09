# SuperMart - Smart Billing System

Java console supermarket project for CE4. JDK 21+, JDBC invoice storage and CSV catalog data, Admin and Cashier roles.

## Run

Use PowerShell from the project root:

```powershell
powershell -ExecutionPolicy Bypass -File .\run-console.ps1
```

The launcher downloads and verifies the pinned MySQL Connector/J driver on its first run.
The launcher uses the local MySQL server on 127.0.0.1:3306.
Run `.\setup-mysql.ps1` once with a local MySQL administrator password to create
`supermart`, `invoices`, and `invoice_migration`. The setup creates a restricted
application account and stores its credential encrypted for the current Windows
user. For a different administrator use `.\setup-mysql.ps1 -AdminUser <name>`.
Then run the launcher from PowerShell or the IntelliJ terminal. It imports invoice
history from data/bills.csv once. Product, user and customer records continue
using CSV. The earlier H2 file is preserved separately.
Plain Main or the launcher with -Csv uses the separate legacy CSV invoice store.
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

The check connects through Connector/J, runs the invoice SELECT and prints each
invoice number, date and total. Zero rows are valid on a fresh database. If needed,
the first successful run imports the existing invoice CSV once. See the
[MySQL practical walkthrough](docs/mysql-practical.md) for the Workbench steps
and what to check if MySQL rejects the login.

## Working features

Login/roles, account management, product CRUD/search/sort, stock receipt/low-stock reporting,
cart editing, percentage/fixed discounts, exact decimal billing, cash/simulated UPI,
saved invoices, restart persistence and sales reports.
CE4 adds two Member C classes: BillingSummary (stream-based totals and paged
cashier history) and InvoiceExporter (individual or batch UTF-8 exports).
Cashier options 3, 5 and 6 demonstrate these. Type next to browse older invoices
when more than ten are saved, or enter multiple invoice IDs in option 6.
SessionMonitor uses timed wait and notifyAll to react to activity and logout.
MySQL is owned by Member C's billing module. The Admin report consumes invoice
records from BillingService. Product, user, and customer repositories use CSV.
Member C has 13 production types; teammates' classes are retained.

## Tests

Use a JDK on PATH, then run:

```powershell
.\tests\run-billing.ps1
.\tests\run-menu-smoke.ps1
.\tests\run-menu-smoke.ps1 -Jdbc # Requires an empty local supermart_test_* schema and test credentials
```

The second script uses temporary CSV copies, including a real application restart.
See [CE4 evaluation guide](docs/ce4-evaluation-guide.md) for rubric mapping, architecture,
exact inputs, expected outputs, test evidence and individual preparation.
See [progress log](docs/member-c-progress.md) for historical milestones.
The earlier [lecture-31 scope](docs/lecture-31-scope.md) is historical; CE4 permits
streams, JDBC and file handling.

## Structure and ownership

src/model: models; src/service: business logic; src/payment: payment/discount contracts;
src/repository: CSV persistence; src/ui: menus; src/util: shared helpers; tests: integration checks.
A: users/security/menus. B: products/inventory. C: cart/billing/payments. D: customers/storage/reports.
The original inventory service integration is shared work, not part of C's 13 types.

Data lives in data/*.csv relative to the project root. Exports go to exports/ and are
not committed. Preserve real data when pulling team updates.

## Prototype limits

UPI and tax rates are demonstrations; no real payment gateway. Invoice insertion and CSV stock updates are separate writes. SHA-256 credential storage is prototype-only.
Evaluation readiness
also requires each member's personal contribution, understanding and live rehearsal.
