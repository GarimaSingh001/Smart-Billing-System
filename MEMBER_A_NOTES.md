# Member A - notes (integration, concepts, viva, commits)

## 1. What is in this folder
**Member A's 11 classes:** `Main`, `User`, `Admin`, `Cashier`, `Role`, `AuthService`, `PasswordUtil`, `MenuHandler`, `AdminMenu`, `CashierMenu`, `AuthenticationException`.

**Extra classes by A (they raise the quality; all are small and explainable):**
`AuditLog` (service), `SessionMonitor` (util), `ConsoleInput` and `MenuAction` (ui).

**Tests (plain `main` methods):** `PasswordUtilTest`, `UserTest`, `AuthServiceTest`, `AuthServiceConcurrencyTest`, `SessionMonitorTest`, `ConsoleInputTest`, `RunAllTests`. 98 checks, all passing.

**`data/users.csv`** contains the two demo users with real SHA-256 hashes.

**`dev-stubs/`** (separate folder) holds throw-away stand-ins for B, C and D's classes so you could compile and run everything on your own. **Never commit them.** Delete each stub as soon as the real class is merged.

## 2. Compile and run (with stubs, for your own testing)
```bash
javac -d out $(find SuperMart/src dev-stubs/src -name "*.java")
cd SuperMart && java -cp ../out test.RunAllTests
java -cp ../out Main
```
In the real repository (no stubs): `javac -d out $(find src -name "*.java")` then `java -cp out Main`.

## 3. Guesses about other members' code - check these first
I could only see the signatures in the work-order PDF, so Member A's code assumes the following. If a teammate's class differs, only the listed place needs a small change. The compiler will point at it.

| Assumption | Used in |
|---|---|
| `Repository<T>`: `loadAll()` and `saveAll(List<T>)` both `throws IOException` (as in Member D's prompt) | `Main` (multi-catch `IOException \| RuntimeException`) |
| `UserRepository`, `ProductRepository`, `CustomerRepository`, `BillRepository` have no-argument constructors | `Main` fields |
| `UserRepository` calls `User.fromCsv(line)` / `user.toCsv()`. `fromCsv` throws `IllegalArgumentException` for a bad line, so the repository must catch `RuntimeException` and skip the line | Member D |
| `new ProductService(Inventory)`, `new InventoryService(Inventory)`, `new CustomerService(List<Customer>)`, `new BillingService(Inventory, int lastInvoiceNumber)` | `Main.loadData()` (one block, marked by a comment) |
| `Inventory.addProduct(Product)` throws no checked exception; `Inventory.getAll()` returns `List<Product>` | `Main` |
| `ProductService`: `addProduct(Product)`, `updateProduct(String id, BigDecimal price, int qty)`, `deleteProduct(String)`, `Product searchById(String)`, `List<Product> searchByName(String)`, `List<Product> listSorted(Comparator<Product>)` | `AdminMenu`, `CashierMenu` |
| `InventoryService`: `receiveStock(String,int)`, `List<Product> getLowStockProducts()`, `boolean isAvailable(String,int)` | `AdminMenu` |
| `ProductComparators.BY_NAME / BY_PRICE / BY_STOCK` are `static Comparator<Product>` fields | `AdminMenu` |
| `new Product(id, name, category, price, quantity, reorderLevel)` and getters `getProductId() getName() getCategory() getPrice() getQuantity() getReorderLevel()` | `AdminMenu`, `CashierMenu` |
| `Cart`: `addItem`, `changeQuantity`, `removeItem`, `getSubtotal`, `isEmpty`, `getItems`, `clear` (as in Member C's prompt) | `CashierMenu` |
| `BillingService.checkout(Cart, String cashierName, String customerId, Discount, Payment)` returns `Bill` | `CashierMenu` |
| `new PercentageDiscount(BigDecimal percent)`, `new FixedDiscount(BigDecimal amount)`, `new CashPayment(BigDecimal tendered)` with `getChange()`, `new UpiPayment(String upiId)` | `CashierMenu` |
| `BillRepository.appendBill(Bill)`, `loadAll()`, `getLastInvoiceNumber()`; `Bill` getters `getInvoiceNo() getDateTime() getCashierName() getCustomerId() getTotal() getPaymentMode()` | `CashierMenu`, `AdminMenu`, `Main` |
| `CustomerService.WALK_IN_ID` (String constant), `Customer findByPhone(String)` (null when absent), `Customer addCustomer(String name, String phone)`, `linkBill(String customerId, String billId)`, `List<Customer> getAllCustomers()`; `Customer.getCustomerId()`, `getName()` | `CashierMenu`, `Main` |
| `SalesReport(List<Bill>)` with `getBillCount()`, `getTotalSales()`, `getBestSellingProducts(int)`, `getSalesPerDay()`; `InvoicePrinter.print(Bill)` | `AdminMenu`, `CashierMenu` |

**One important rule for Member D:** `System.in` must be wrapped by only one `Scanner` in the whole program, otherwise piped or fast input gets lost. Member A's menus use `ConsoleInput`, which wraps the Scanner created in `Main`. If `InputHelper` creates its own Scanner, do not call it from code that also uses the menus.

## 4. Syllabus concepts and where they appear (use this for the "Concept integration" table)

| Syllabus topic | Where in Member A's code |
|---|---|
| Classes, objects, constructors, `this`, `static` | `User` (constructor, `this.passwordHash`), `PasswordUtil` (static utility, private constructor), `AuthService.MAX_FAILED_ATTEMPTS` (static constant) |
| Inheritance | `Admin` and `Cashier` extend `User`; `AdminMenu` and `CashierMenu` extend `MenuHandler` |
| Abstraction / abstract classes | `User` (abstract `getMenuTitle`, `getAccessSummary`), `MenuHandler` (abstract `show`) |
| Polymorphism | `Main.createMenu` returns a `MenuHandler` that is an `AdminMenu` or `CashierMenu`; `user.getMenuTitle()` differs per subclass; `User.create` factory |
| Interfaces | `Comparable<User>` on `User`; `MenuAction` functional interface; `Runnable` in `SessionMonitor`; `Repository<T>` used in `Main.loadSafely` |
| Enum | `Role` with fields and `fromString` |
| Nested classes | `ConsoleInput.InputClosedException`, `ConsoleInput.SessionExpiredException` |
| Multi-dimensional arrays | `String[][]` menu tables in `AdminMenu`/`CashierMenu`, rendered by `MenuHandler.printMenu` |
| Strings, formatting, `StringBuilder` | `printMenu`, `printTable`, `PasswordUtil.hash` hex building, `String.format("%-10s")`, `String.join`, `split`, `matches` |
| Wrapper classes | `Integer.parseInt`, `Integer.getInteger` (idle seconds), `Optional<Integer>`, `AtomicLong` |
| Checked / unchecked exceptions, `try/catch/finally` | `AuthenticationException` (checked), `InputClosedException` (unchecked), `Main.run` (`finally` saves data), `MenuHandler.execute` (`finally` prints a blank line) |
| Multi-catch | `Main.loadSafely`, `Main.saveAll`, `ConsoleInput.readRaw`, `MenuHandler.execute` |
| Propagation, `throw`/`throws`, custom exceptions | `AuthService.login throws AuthenticationException` up to `Main.authenticate`; `NoSuchAlgorithmException` wrapped as `IllegalStateException` in `PasswordUtil` |
| Collections: `HashMap`, `HashSet`, `ArrayList` | `AuthService` (`Map<String,User>`, `Set<String> lockedUsers`, `Map<String,Integer> failedAttempts`) |
| `Deque` / `ArrayDeque`, `Iterator` | `AuditLog` (bounded log, `descendingIterator`), `MenuHandler` breadcrumb, `AuthService.removeUser` (iterator removal) |
| `Comparable`, `Comparator`, `Collections` utilities | `User.compareTo`, `Collections.sort`, `Collections.unmodifiableList`, `Comparator.comparing(Bill::getDateTime).reversed()` |
| `TreeMap` | `AdminMenu.viewSalesReports` (sales per day in date order) |
| Threads: `Runnable`, `start`, `sleep`, `join`, `interrupt`, daemon | `SessionMonitor` (daemon thread, sleep loop, interrupt + join on logout) |
| Thread states | `SessionMonitor.getThreadState()` and `SessionMonitorTest` (NEW, TIMED_WAITING, TERMINATED) |
| Race conditions, `synchronized`, atomicity, visibility | `AuthService` (synchronized methods), `AuditLog`, `SessionMonitor` (`AtomicLong`, `volatile`), `AuthServiceConcurrencyTest` (40 threads, exactly one lock) |
| Shutdown hook (a thread) | `Main.run` saves data on Ctrl+C; `AtomicBoolean` prevents a double save |
| `Optional`, switch expressions, `instanceof` patterns (Java 17-21) | `AuthService.findByUsername`, `User.create`, `Main.createMenu`, `payment instanceof CashPayment cash` |
| Input validation, debugging, test structure | `ConsoleInput`, all `*Test` classes with `TestSupport` |

## 5. Viva questions you should be able to answer
1. **Why is `User` abstract?** A plain `User` makes no sense; each role must define its own menu title. It forces subclasses to implement `getMenuTitle()`.
2. **Where is polymorphism?** `Main.createMenu` holds either menu in a `MenuHandler` variable and calls `show()`; the right version runs.
3. **Why a hash and not the password?** If the CSV leaks, passwords are not readable. SHA-256 is one-way. `verify` compares the hashes with `MessageDigest.isEqual` (constant time).
4. **What is the weakness of plain SHA-256?** No salt, so equal passwords give equal hashes and it is fast to brute-force. Real systems use bcrypt or PBKDF2. Future scope.
5. **How does the lockout work?** `failedAttempts` map counts per username; at 3 the name goes into `lockedUsers`; a success resets the count; an admin can `unlock`.
6. **Why is `login` synchronized?** Two threads could read the same counter and both think it is attempt 2. The concurrency test proves exactly one thread triggers the lock.
7. **What does `SessionMonitor` do?** A daemon thread sleeps in a loop and sets `expired` after the idle time. `ConsoleInput` checks it after each input. A daemon thread does not keep the JVM alive.
8. **Why can the timeout only act after the next input?** `Scanner.nextLine()` blocks and cannot be interrupted, so the check happens when the user finally presses Enter.
9. **Why `finally` in `Main.run`?** Data is saved even if an unexpected exception or end of input happens.
10. **Why `catch (Exception e)` in `MenuHandler.execute`?** It is the single boundary where any service failure becomes a clear message so the program never crashes. Input-closed and session-expired are rethrown first.
11. **Checked vs unchecked?** `AuthenticationException` is checked, so the compiler forces callers to handle a failed login. `InputClosedException` is unchecked because it is a rare, unrecoverable signal.
12. **Why `HashMap` for users?** O(1) lookup by username; keys are lowercase so the login is case-insensitive.
13. **Why does `AuthService.removeUser` use an `Iterator`?** Removing during a for-each loop would throw `ConcurrentModificationException`; `iterator.remove()` is safe.
14. **What is JDBC and why not used?** The Java API for databases (MySQL). The project uses CSV for simplicity; JDBC is the planned next step.

## 6. Commit plan (at least 8 commits, one merged pull request)
Branch: `feature/member-a-users`. Commit each step separately, and push daily.

1. `Add repository skeleton, folder layout and .gitignore`
2. `Add Role enum and abstract User with CSV support`
3. `Add Admin and Cashier subclasses`
4. `Add PasswordUtil with SHA-256 hashing and policy check`
5. `Add AuthenticationException and AuthService with 3-attempt lockout`
6. `Add AuditLog and user management in AuthService`
7. `Add ConsoleInput and abstract MenuHandler`
8. `Add AdminMenu and CashierMenu`
9. `Add SessionMonitor idle timeout thread`
10. `Add Main with load, login loop, save on exit and shutdown hook`
11. `Add unit tests for passwords, users, login and lockout`
12. `Add concurrency and session monitor tests`
13. `Add README with setup steps, status and milestone log`

Open a pull request into `main`, ask one teammate to review, merge, then confirm `javac -d out $(find src -name "*.java")` still compiles.

## 7. Demo script for Member A's part
1. Start the program, log in as `cashier` with a wrong password (clear message, "2 attempt(s) left"), then the right one.
2. Show that the cashier menu has 4 options; log out.
3. Log in as `admin`: a different menu with 5 options (polymorphism).
4. Manage Users: add a user, view the audit log, reset a password.
5. Fail a login 3 times: account locked. As admin, unlock it.
6. Close the program and start again: all data is still there.
7. Run `java -cp out test.RunAllTests` and show the passing checks.

## 8. Known limits (say these yourself before the examiner asks)
- Lockout and the audit log live in memory for one run only.
- Passwords are hidden only when run in a real terminal; some IDE consoles echo them (Java cannot hide input there).
- Unsalted SHA-256 is what the work order specifies; salted hashing is future scope.
