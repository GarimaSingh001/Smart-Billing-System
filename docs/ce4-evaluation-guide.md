# CE4 evaluation guide - 8 December 2026

Evaluation window: 14-18 December 2026. Source: university circular CUIET/CSE/ACAD/2026/414, Annexure A.

## Scope and honest status

Exactly two production classes were added to Member C: service.BillingSummary and service.InvoiceExporter. Member C now has 11 production types (including Payment and Discount interfaces). One new test class is test support, not a production feature.
The nine retained types are CartItem, Cart, Bill, BillingService, Payment, CashPayment, UpiPayment, Discount and InsufficientStockException.
Discount.fixed and Discount.percentage return lambdas implementing Discount.apply. Both options remain available at checkout.
## JDBC update

Run setup-mysql.ps1 once to create the local MySQL database and invoice and catalog tables,
then start the PowerShell launcher. Checkouts use a prepared INSERT and the
invoice number primary key rejects duplicates. History, summary and sales
reports read JDBC rows through ResultSet. The database preserves a versioned
invoice snapshot with the original prices and exact totals. Member C owns the
invoice module. The admin report reads invoices through BillingService.
JdbcCatalog reads and writes the users, products and customers tables. All
three catalog writes commit together at logout or exit, separately from invoices.

Multithreading is demonstrated by SessionMonitor. Main starts the daemon at login,
the console and monitor share synchronized activity state. The monitor waits for
activity or the idle deadline, and notifyAll signals activity or logout. Logout
interrupts and joins the worker. BillingSummary uses lambdas and streams. Repository<T>,
JdbcCatalog uses a generic table implementation with typed row mapping and prepared inserts.

Producer-consumer coordination is demonstrated by BoundedMessageQueue and
ProducerConsumerDemo. Run `.\run-console.ps1 -DemoProducerConsumer`. The bounded queue uses
`while` guarded waits: producers wait while full, consumers wait while empty, and both
recheck the condition after every wakeup. `put`, `take`, and `close` update state while
holding the same object's monitor and call `notifyAll()` after changing the condition.
Closing wakes blocked consumers; they drain queued messages and then receive `null`.

Product CSV import/export is available in Admin > Manage Products. The import parses and
validates all rows and checks duplicate IDs before adding products to memory. Catalog
changes follow the existing save flow and reach MySQL on logout or exit.

For a direct JDBC query demonstration, use Admin > Manage Products > Search products by
category (JDBC). The menu passes a `Category` to `JdbcCatalog.findProductsByCategory`.
That method binds `category.name()` with `PreparedStatement.setString`, calls
`executeQuery()`, advances the cursor with `ResultSet.next()`, and reuses `readProduct()`
to map typed columns into Java objects. The query uses `WHERE category = ?`; the user
input is a bound value and is not concatenated into SQL.

Customer lookup is part of cashier checkout. `CashierMenu.chooseCustomer()` calls
`JdbcCatalog.findCustomerByPhone()`, which binds the phone with `setString(1, ...)`, reads
the matching `ResultSet` row, and constructs a `Customer`. `CustomerService.remember()`
keeps that JDBC-loaded customer in the session list so the invoice link is included when
the catalog is saved. A customer registered during the current session is also saved to
MySQL immediately.

When a phone number is not found, checkout validates the name and phone with
`CustomerService.prepareCustomer()`, then calls `JdbcCatalog.insertCustomer()`. That method
binds all customer values and uses `executeUpdate()`; only after the insert succeeds is the
customer added to the in-memory list. This demonstrates the JDBC create and read paths.

The cashier's Update Customer option demonstrates JDBC update. It looks up the customer by
phone, validates the replacement name/phone, preserves linked invoice IDs, and calls
`JdbcCatalog.updateCustomer()`. That method binds each value and runs an `UPDATE` with
`executeUpdate()`; the session copy is replaced only after the database update succeeds.

The earlier lecture-31 limit is superseded for CE4: BillingSummary demonstrates stream filter/map/reduce, a lambda and method references. Existing simple code remains readable. This project now demonstrates JDBC and text file export.

## Rubric evidence

| Criterion | Marks | Evidence and demonstration |
|---|---:|---|
| Functional completeness/integration | 7 | Main login, product CRUD, cart/discount/payment, stock update, saved invoice, reports; new summary/export wired to CashierMenu |
| Reliability/testing/quality | 4 | run-billing.ps1 and run-menu-smoke.ps1; invalid input, failed payment, overselling, save rollback, restart, exact totals, export errors |
| GitHub/documentation/readiness | 4 | Source, README, this guide, test scripts, progress log and actual commits; no fabricated contributions |
| Demonstration/explanation | 4 | Script below: sale, restart, report and export; expected numeric outputs |
| Technical understanding/design | 4 | Encapsulation, Payment/Discount polymorphism, defensive Bill snapshots, collections, Repository<T>, exceptions, JDBC, streams and existing synchronized/thread code |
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
Rehearse with test data. The automated menu test runs against a separate seeded MySQL schema.

## Non-JDBC rubric demonstrations

### Product CSV import/export

1. Create a UTF-8 text file such as `data/products-demo.csv` with this header and sample rows. Choose product IDs that are not already in the catalog.

```csv
product_id,name,category,price,quantity,reorder_level,expiry_date
DEMO901,Demo Yogurt,DAIRY,35.50,12,3,2027-06-30
DEMO902,Demo Rice,GROCERY,80.00,25,5,
```

2. Log in as admin, open **Manage Products**, choose **Import products from CSV**, and enter `data/products-demo.csv`.
3. Expected result: `Imported 2 product(s).` Invalid fields, duplicate IDs, or an existing catalog ID produce a line-specific error; the file is validated before rows are added.
4. Choose **Export products to CSV** and enter a new path such as `exports/products-demo.csv`. Open the file and confirm the seven columns and expiry values are present. Export uses CREATE_NEW and reports an error instead of overwriting an existing file.
5. The import adds to the current in-memory catalog. Changes are persisted with the project's regular catalog save on logout or exit. Re-importing the same IDs is expected to be rejected as duplicates.

`ProductCsvService` uses UTF-8 readers/writers and try-with-resources for output. `Product.fromCsv()` converts each row into a `Product` or `PerishableProduct`. The current model disallows commas in product IDs and names, so rows use simple comma-separated fields without quoted commas.

### Producer-consumer monitor demo

Run `powershell -ExecutionPolicy Bypass -File .\run-console.ps1 -DemoProducerConsumer`. This compiles the project and starts the demo without logging in or connecting to MySQL. It uses a capacity-two `BoundedMessageQueue` with one producer and one consumer. Expected result: five `stock-check-*` messages are produced and consumed once each; output order may interleave because both threads run concurrently. The producer closes the queue; the consumer drains remaining messages and exits when `take()` returns `null`.

Explain the guarded conditions: `put()` waits in a `while` loop while full; `take()` waits in a `while` loop while empty. Each method rechecks its condition after waking because a notification does not guarantee that the condition is now true. State changes happen while holding the queue monitor, and `notifyAll()` wakes threads waiting on that monitor. `close()` also calls `notifyAll()` so a waiting consumer can finish.

## Architecture and data flow

Main loads repositories -> shared Inventory and services -> role-specific menu.
CashierMenu -> Cart -> BillingService -> Payment -> BillRepository.
BillingService checks all stock, calculates subtotal/discount/tax, constructs a snapshot, accepts payment, deducts stock and saves the invoice. A save failure restores in-memory stock. Only success clears the cart and advances the invoice counter.
CashierMenu -> BillingService.loadInvoiceHistory -> BillingSummary -> read-only totals and paged results.
CashierMenu -> own saved invoice -> InvoiceExporter -> existing InvoicePrinter.format -> UTF-8 text file.
MySQL tables: products contain ID/name/category/price/quantity/reorder level and optional expiry; users contain role and hashed credentials; customers contain identifying/contact fields; bills contain versioned totals and encoded item snapshots in MySQL. The setup initializes the MySQL schema.

## Explain the two new classes

BillingSummary: validate inputs; stream invoices; filter by cashier; collect matching bills; map each monetary getter; reduce with BigDecimal.add starting at 0.00. Store final totals, expose getters. It has no file or stock side effects. This is an all-history report, not a shift/date report.
InvoiceExporter: tokenize batch ID input using StreamTokenizer over a StringReader, deduplicate in input order with LinkedHashSet, accept an output directory; validate invoice number; create directory; open a UTF-8 writer with CREATE_NEW; reuse invoice formatting; close using try-with-resources; return the file path. CREATE_NEW prevents overwriting previous exports. The menu permits only invoices belonging to the logged-in cashier. Export failure does not reverse a completed sale.

## Test evidence (8 December 2026)

Full source compilation and all tests in run-billing.ps1 passed. Ce4BillingTest checks cashier isolation, empty totals, exact tax/discount/total, blank cashier rejection, exported contents, duplicate rejection, filename validation and invalid-directory errors.
Full process smoke checks passed: cashier sale/change/invoice/stock; restart invoice lookup; CE4 summary/export menu; admin add/update/low-stock/restock/availability/delete/report.
Tests are evidence of exercised cases, not a guarantee of every possible input or a promised grade.

## Limits and preparation still requiring you

UPI is simulated. Category tax rates are samples. inventory and invoice writes are not a single crash-atomic transaction. Export is text, not PDF. SHA-256 credentials are prototype security. Existing synchronization is not a multi-terminal transaction system. File export is designed for a trusted local project directory.
The circular requires significant personal contribution and warns against directly submitting AI-generated work without it. Review the code, choose and implement a meaningful improvement yourself, run and explain your own test cases, and record your real contribution. Practise explaining why BigDecimal, why relational tables, why defensive copies and why streams belong in a read-only report.
Team members must verify their own modules. Submit the GitHub link through the circular's form yourself; no form submission or attendance claim has been made by this tool.
