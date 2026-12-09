# CE4 evaluation guide - 8 December 2026

Evaluation window: 14-18 December 2026. Source: university circular CUIET/CSE/ACAD/2026/414, Annexure A.

## Scope and honest status

Exactly two production classes were added to Member C: service.BillingSummary and service.InvoiceExporter. Member C now has 13 production types (including Payment and Discount interfaces). One new test class is test support, not a production feature.
The existing 11 are CartItem, Cart, Bill, BillingService, Payment, CashPayment, UpiPayment, Discount, PercentageDiscount, FixedDiscount and InsufficientStockException.
## JDBC update

Run setup-mysql.ps1 once to create the database and both tables on local MySQL.
Then run the PowerShell launcher for MySQL invoice storage. On first startup the existing
bill CSV is imported once. Subsequent checkouts use a prepared INSERT and a primary
key to reject duplicate invoice numbers. Invoice history, cashier summary and admin
sales reports read JDBC rows through ResultSet. The database stores an invoice number
and a versioned snapshot representing the original item prices and exact totals.
User, product and customer files remain CSV. Invoice and stock writes are separate.
MySQL storage belongs to Member C. The admin report consumes invoice records through
BillingService and has no repository or database dependency.

Multithreading is demonstrated by SessionMonitor. Main starts the daemon at login,
the console and monitor share synchronized activity state. The monitor waits for
activity or the idle deadline, and notifyAll signals activity or logout. Logout
interrupts and joins the worker. BillingSummary uses lambdas and streams. Repository<T>,
CsvFileRepository<T> and Main.loadSafely demonstrate generics.

The earlier lecture-31 limit is superseded for CE4: BillingSummary demonstrates stream filter/map/reduce, a lambda and method references. Existing simple code remains readable. This project now demonstrates both JDBC and CSV.

## Rubric evidence

| Criterion | Marks | Evidence and demonstration |
|---|---:|---|
| Functional completeness/integration | 7 | Main login, product CRUD, cart/discount/payment, stock update, saved invoice, reports; new summary/export wired to CashierMenu |
| Reliability/testing/quality | 4 | run-billing.ps1 and run-menu-smoke.ps1; invalid input, failed payment, overselling, save rollback, restart, exact totals, export errors |
| GitHub/documentation/readiness | 4 | Source, README, this guide, test scripts, progress log and actual commits; no fabricated contributions |
| Demonstration/explanation | 4 | Script below: sale, restart, report and export; expected numeric outputs |
| Technical understanding/design | 4 | Encapsulation, Payment/Discount polymorphism, defensive Bill snapshots, collections, Repository<T>, exceptions, CSV, streams and existing synchronized/thread code |
| Communication/individual understanding | 2 | Member C explains checkout order, decimal rounding, failures, streams and export choices in own words |

## Setup

JDK 21 or newer. Open project in IntelliJ, use Main with project root as working directory.
PowerShell: powershell -ExecutionPolicy Bypass -File .\run-console.ps1
The launcher compiles source before starting Main. On this laptop it uses the installed JDK 26; elsewhere it falls back to javac/java on PATH.
Tests: .\tests\run-billing.ps1 then .\tests\run-menu-smoke.ps1 with the JDK bin directory on PATH.

## Exact demonstration

1. Start Main. Login option 1, username cashier, password cash123.
2. Create New Bill 1; Add item 1; product P005; quantity 2.
3. Checkout 4; blank customer phone; percentage discount 2; percentage 10; cash payment 1; tender 200.
4. With sample price 66 and sample dairy tax 5%, subtotal is 132.00, discount 13.20, tax 5.94, total 124.74, change 75.26. Stock decreases by 2. Record the displayed invoice number.
5. Cashier option 5 shows MY SALES SUMMARY for all saved invoices belonging to this cashier. It includes earlier sales, so totals may exceed this single example.
6. Cashier option 6 accepts one or more invoice numbers separated by spaces or commas. Each matching invoice is written to exports/<invoice>.txt. Repeating an ID in the same request produces one export. An existing file is preserved and reported as an error.
7. Logout 4 then exit 2. Restart, log in, choose 3 and enter the invoice number to prove persistence. Type next when older pages are available.
8. Log in as admin/admin123. Option 1 manages products, option 2 manages stock (submenu 2 shows low stock), option 3 shows sales reports. Logout 5.
9. Rejection examples: request more than available stock; tender 1 for a payable bill; export a nonexistent invoice. Show readable errors and verify no extra sale was recorded.
Do not reset real project CSVs for rehearsal. The automated menu test uses isolated temporary copies.

## Architecture and data flow

Main loads repositories -> shared Inventory and services -> role-specific menu.
CashierMenu -> Cart -> BillingService -> Payment -> BillRepository.
BillingService checks all stock, calculates subtotal/discount/tax, constructs a snapshot, accepts payment, deducts stock and saves the invoice. A save failure restores in-memory stock. Only success clears the cart and advances the invoice counter.
CashierMenu -> BillingService.loadInvoiceHistory -> BillingSummary -> read-only totals and paged results.
CashierMenu -> own saved invoice -> InvoiceExporter -> existing InvoicePrinter.format -> UTF-8 text file.
CSV records: products contain ID/name/category/price/quantity/reorder level and optional expiry; users contain role and hashed credentials; customers contain identifying/contact fields; bills contain versioned totals and encoded item snapshots. The MySQL setup initializes the schema. The launcher imports legacy CSV bill history. The previous H2 store remains a separate file.

## Explain the two new classes

BillingSummary: validate inputs; stream invoices; filter by cashier; collect matching bills; map each monetary getter; reduce with BigDecimal.add starting at 0.00. Store final totals, expose getters. It has no file or stock side effects. This is an all-history report, not a shift/date report.
InvoiceExporter: tokenize batch ID input using StreamTokenizer over a StringReader, deduplicate in input order with LinkedHashSet, accept an output directory; validate invoice number; create directory; open a UTF-8 writer with CREATE_NEW; reuse invoice formatting; close using try-with-resources; return the file path. CREATE_NEW prevents overwriting previous exports. The menu permits only invoices belonging to the logged-in cashier. Export failure does not reverse a completed sale.

## Test evidence (8 December 2026)

Full source compilation and all tests in run-billing.ps1 passed. Ce4BillingTest checks cashier isolation, empty totals, exact tax/discount/total, blank cashier rejection, exported contents, duplicate rejection, filename validation and invalid-directory errors.
Full process smoke checks passed: cashier sale/change/invoice/stock; restart invoice lookup; CE4 summary/export menu; admin add/update/low-stock/restock/availability/delete/report.
Tests are evidence of exercised cases, not a guarantee of every possible input or a promised grade.

## Limits and preparation still requiring you

UPI is simulated. Category tax rates are samples. CSV inventory and invoice writes are not a single crash-atomic transaction. Export is text, not PDF. SHA-256 credentials are prototype security. Existing synchronization is not a multi-terminal transaction system. File export is designed for a trusted local project directory.
The circular requires significant personal contribution and warns against directly submitting AI-generated work without it. Review the code, choose and implement a meaningful improvement yourself, run and explain your own test cases, and record your real contribution. Practise explaining why BigDecimal, why CSV, why defensive copies and why streams belong in a read-only report.
Team members must verify their own modules. Submit the GitHub link through the circular's form yourself; no form submission or attendance claim has been made by this tool.
