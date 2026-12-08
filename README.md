# SuperMart - Smart Billing System

Java console supermarket project for CE4. JDK 21+, CSV persistence, Admin and Cashier roles.

## Run

Open in IntelliJ and run Main with the project root as working directory, or use PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File .\run-console.ps1
```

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
```

The second script uses temporary CSV copies, including a real application restart.
See [CE4 evaluation guide](docs/ce4-evaluation-guide.md) for rubric mapping, architecture,
exact inputs, expected outputs, test evidence and individual preparation.
See [progress log](docs/member-c-progress.md) for historical milestones.
The earlier [lecture-31 scope](docs/lecture-31-scope.md) is historical; CE4 permits
streams and file handling. The source audit permits streams in BillingSummary.

## Structure and ownership

src/model: models; src/service: business logic; src/payment: payment/discount contracts;
src/repository: CSV persistence; src/ui: menus; src/util: shared helpers; tests: integration checks.
A: users/security/menus. B: products/inventory. C: cart/billing/payments. D: customers/storage/reports.
The original inventory service integration is shared work, not part of C's 13 types.

Data lives in data/*.csv relative to the project root. Exports go to exports/ and are
not committed. Preserve real data when pulling team updates.

## Prototype limits

UPI and tax rates are demonstrations; no real payment gateway. CSV files are not a
crash-atomic database transaction. SHA-256 credential storage is prototype-only.
JDBC remains future scope; the rubric accepts file handling. Evaluation readiness
also requires each member's personal contribution, understanding and live rehearsal.
