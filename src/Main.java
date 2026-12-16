import exception.AuthenticationException;
import java.io.IOException;
import java.util.List;
import java.util.Scanner;
import model.Bill;
import model.Customer;
import model.Product;
import model.User;
import repository.BillRepository;
import repository.JdbcBillRepository;
import repository.JdbcCatalog;
import repository.JdbcLoginHistoryRepository;
import service.AuditLog;
import service.AuthService;
import service.BillingService;
import service.CustomerService;
import service.InventoryService;
import service.ProductService;
import ui.AdminMenu;
import ui.CashierMenu;
import ui.ConsoleInput;
import ui.MenuHandler;
import util.Inventory;
import util.SessionMonitor;
import util.ProducerConsumerDemo;
import util.FileStreamsDemo;
import java.nio.file.Path;

/** Entry point: loads data, shows the login screen, opens the menu for the user's role and saves on exit. */
public class Main {

    private static final int IDLE_TIMEOUT_SECONDS = Integer.getInteger("supermart.idleSeconds", 600);

    private final Scanner scanner = new Scanner(System.in);
    private final ConsoleInput console = new ConsoleInput(scanner, null);
    private final AuditLog auditLog = new AuditLog(200);
    private boolean exitSaveDone;

    private JdbcCatalog catalog;

    private AuthService authService;
    private Inventory inventory;
    private ProductService productService;
    private InventoryService inventoryService;
    private BillingService billingService;
    private CustomerService customerService;

    /** Starts SuperMart. */
    public static void main(String[] args) {
        if (args.length == 1 && "--demo-producer-consumer".equals(args[0])) {
            ProducerConsumerDemo.run();
            return;
        }
        if (args.length == 1 && "--demo-file-streams".equals(args[0])) {
            try {
                FileStreamsDemo.run(Path.of("demo-file-output"));
            } catch (IOException failure) {
                System.err.println("File stream demo failed: " + failure.getMessage());
                System.exit(1);
            }
            return;
        }
        if (args.length == 1 && "--check-database".equals(args[0])) {
            System.exit(checkDatabase());
            return;
        }
        new Main().run();
    }

    private void run() {
        // The hook also saves data when the window is closed or the user presses Ctrl+C.
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() { saveOnExit(); }
        }, "save-on-exit"));
        try {
            loadData();
            loginLoop();
        } catch (ConsoleInput.InputClosedException e) {
            System.out.println("\n[INFO] Input closed. Shutting down.");
        } catch (IOException e) {
            System.out.println("[ERROR] Could not start SuperMart: " + e.getMessage());
        } finally {
            saveOnExit();
        }
    }

    // ------------------------------------------------------------------ startup

    private void loadData() throws IOException {
        String jdbcUrl = configuredJdbcUrl();
        String username = databaseSetting("SUPERMART_MYSQL_USER");
        String password = databaseSetting("SUPERMART_MYSQL_PASSWORD");
        catalog = new JdbcCatalog(jdbcUrl, username, password);
        JdbcLoginHistoryRepository loginHistoryRepository =
                new JdbcLoginHistoryRepository(jdbcUrl, username, password);
        BillRepository billRepository = new JdbcBillRepository(jdbcUrl, username, password);
        int lastInvoiceNumber = billRepository.getLastInvoiceNumber();
        System.out.println("[INFO] Storage: JDBC (MySQL)");
        List<User> users = catalog.users().loadAll();
        if (users.isEmpty()) {
            throw new IOException("MySQL has no SuperMart users. Run setup-mysql.ps1 to prepare the catalog.");
        }
        List<Product> products = catalog.products().loadAll();
        List<Customer> customers = catalog.customers().loadAll();

        authService = new AuthService(users, auditLog, loginHistoryRepository);
        inventory = new Inventory();
        for (Product product : products) {
            inventory.addProduct(product);
        }
        // Only this block depends on constructors owned by Members B, C and D.
        productService = new ProductService(inventory);
        inventoryService = new InventoryService(inventory);
        customerService = new CustomerService(customers);
        billingService = new BillingService(inventory, lastInvoiceNumber, billRepository);
        System.out.printf("[INFO] Loaded %d user(s), %d product(s), %d customer(s).%n",
                users.size(), products.size(), customers.size());
    }

    private static String configuredJdbcUrl() throws IOException {
        String url = System.getProperty("supermart.jdbcUrl", "").trim();
        if (url.isEmpty()) {
            throw new IOException("MySQL is required. Start SuperMart with run-console.ps1.");
        }
        return url;
    }

    private static String databaseSetting(String name) throws IOException {
        String value = System.getenv(name);
        // IntelliJ starts Main directly. Only use the local credential for our local database.
        if ((value == null || value.isBlank()) && Boolean.getBoolean("supermart.localCredential")
                && "jdbc:mysql://127.0.0.1:3306/supermart?sslMode=REQUIRED".equals(configuredJdbcUrl())) {
            String field = "SUPERMART_MYSQL_USER".equals(name) ? "UserName" : "GetNetworkCredential().Password";
            String script = "$ErrorActionPreference='Stop'; "
                    + "(Import-Clixml -LiteralPath 'data/mysql-credential.xml')." + field;
            Process reader = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                    "-Command", script).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            try (java.io.InputStream output = reader.getInputStream()) {
                value = new String(output.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).strip();
                if (reader.waitFor() != 0) throw new IOException("Cannot read local MySQL credential.");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Credential loading interrupted", e);
            }
        }
        if (value == null || value.isBlank()) {
            throw new IOException("Run setup-mysql.ps1, then start SuperMart with run-console.ps1.");
        }
        return value;
    }

    private static int checkDatabase() {
        try {
            String url = configuredJdbcUrl();
            String username = databaseSetting("SUPERMART_MYSQL_USER");
            String password = databaseSetting("SUPERMART_MYSQL_PASSWORD");
            JdbcCatalog catalog = new JdbcCatalog(url, username, password);
            List<Bill> bills = new JdbcBillRepository(url, username, password).loadAll();
            System.out.println("Connected to MySQL. Invoice SELECT succeeded.");
            System.out.printf("Users: %d, products: %d, customers: %d%n",
                    catalog.users().loadAll().size(), catalog.products().loadAll().size(),
                    catalog.customers().loadAll().size());
            System.out.println("Saved invoices: " + bills.size());
            for (Bill bill : bills) {
                System.out.printf("%s | %s | %s%n", bill.getInvoiceNo(),
                        bill.getDateTime().toLocalDate(), bill.getTotal().toPlainString());
            }
            return 0;
        } catch (IOException failure) {
            System.err.println("MySQL check failed: " + failure.getMessage());
            return 1;
        }
    }

    // -------------------------------------------------------------------- login

    private void loginLoop() {
        while (true) {
            System.out.println("\n" + "=".repeat(64));
            System.out.println("            SUPERMART - Billing and Inventory System");
            System.out.println("=".repeat(64));
            System.out.println(" 1. Login");
            System.out.println(" 2. Exit");
            System.out.println("-".repeat(64));
            if (console.readInt("Enter choice [1-2]: ", 1, 2) == 2) {
                System.out.println("Goodbye!");
                return;
            }
            User user = authenticate();
            if (user != null) {
                runSession(user);
            }
        }
    }

    /** Gives the user up to MAX_FAILED_ATTEMPTS tries; returns null when the login was cancelled or failed. */
    private User authenticate() {
        for (int attempt = 1; attempt <= AuthService.MAX_FAILED_ATTEMPTS; attempt++) {
            String username = console.readLine("Username (blank to cancel): ");
            if (username.isEmpty()) {
                return null;
            }
            String password = console.readPassword("Password: ");
            try {
                return authService.login(username, password);
            } catch (AuthenticationException e) {
                System.out.println("[ERROR] " + e.getMessage());
                if (authService.isLocked(username)) {
                    return null;
                }
            }
        }
        System.out.println("[ERROR] Too many attempts. Returning to the main screen.");
        return null;
    }

    private void runSession(User user) {
        SessionMonitor monitor = new SessionMonitor(IDLE_TIMEOUT_SECONDS * 1000L, 1000L);
        monitor.start();
        try {
            MenuHandler menu = createMenu(user, monitor); // polymorphism: Admin or Cashier menu
            menu.show();
            System.out.println("[INFO] " + user.getUsername() + " logged out.");
        } catch (ConsoleInput.SessionExpiredException e) {
            auditLog.record(user.getUsername(), "Session expired");
            System.out.println("\n[WARN] Session expired after " + IDLE_TIMEOUT_SECONDS
                    + " seconds of inactivity. Please log in again.");
        } finally {
            monitor.stop();
            checkpoint();
        }
    }

    private MenuHandler createMenu(User user, SessionMonitor monitor) {
        switch (user.getRole()) {
            case ADMIN: return new AdminMenu(scanner, user, monitor, authService, productService,
                    inventoryService, billingService, auditLog, catalog);
            case CASHIER: return new CashierMenu(scanner, user, monitor, productService, inventoryService,
                    billingService, customerService, auditLog, catalog);
            default: throw new IllegalArgumentException("Unsupported role");
        }
    }

    // ------------------------------------------------------------------ saving

    /** Saves quietly after every logout so little data is lost if the program is killed. */
    private void checkpoint() {
        saveAll(false);
    }

    private synchronized void saveOnExit() {
        if (!exitSaveDone) {
            exitSaveDone = true;
            saveAll(true);
        }
    }

    private synchronized void saveAll(boolean announce) {
        if (authService == null) {
            return; // nothing was loaded, so there is nothing to overwrite
        }
        try {
            catalog.saveAll(authService.getAllUsers(), inventory.getAll(), customerService.getAllCustomers(),
                    inventory.getPendingMovements());
            inventory.clearPendingMovements();
            if (announce) {
                System.out.println("[INFO] All data saved.");
            }
        } catch (IOException | RuntimeException e) {
            System.out.println("[ERROR] Could not save data: " + e.getMessage());
        }
    }
}
