# SuperMart - Smart Billing System

Java console supermarket project for CE4. JDK 21+, JDBC invoice storage and CSV catalog data, Admin and Cashier roles.

## Run

Use PowerShell from the project root:

```powershell
powershell -ExecutionPolicy Bypass -File .\run-console.ps1
```

The launcher downloads and verifies the pinned H2 JDBC driver on its first run.
It opens the local database at data/supermart.mv.db and imports existing
data/bills.csv history once in a transaction. Product, user and customer records
continue using CSV. Plain Main or the launcher with -Csv runs the legacy CSV mode.
The two invoice stores do not synchronize after the initial import. Use JDBC mode
consistently for the evaluation. An IntelliJ configuration can use the H2 jar in lib,
project root as its working directory, and VM option
`-Dsupermart.jdbcUrl=jdbc:h2:file:./data/supermart`.

Demo logins: admin / admin123, cashier / cash123. Credentials are for this prototype.

## Working features

Login/roles, account management, product CRUD/search/sort, stock receipt/low-stock reporting,
cart editing, percentage/fixed discounts, exact decimal billing, cash/simulated UPI,
saved invoices, restart persistence and sales reports.
CE4 adds two Member C classes: BillingSummary (stream-based cashier totals) and
InvoiceExporter (UTF-8 invoice files). Cashier options 5 and 6 demonstrate these.
Member C has 13 production types; teammates' classes are retained.

## Tests

Use a JDK on PATH, then run:

```powershell
.\tests\run-billing.ps1
.\tests\run-menu-smoke.ps1
.\tests\run-menu-smoke.ps1 -Jdbc # After installing the driver through the launcher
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
