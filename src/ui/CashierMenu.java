package ui;

import exception.InsufficientStockException;
import exception.InvalidInputException;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import model.Bill;
import model.Cart;
import model.CartItem;
import model.Customer;
import model.Product;
import model.User;
import payment.CashPayment;
import payment.Discount;
import payment.FixedDiscount;
import payment.Payment;
import payment.PercentageDiscount;
import payment.UpiPayment;
import service.AuditLog;
import service.BillingService;
import service.BillingSummary;
import service.InvoiceExporter;
import service.CustomerService;
import service.InventoryService;
import service.ProductService;
import repository.JdbcCatalog;
import util.SessionMonitor;

/** Menu for billing counter staff; every option only calls a service. */
public class CashierMenu extends MenuHandler {

    private static final String[][] MAIN_OPTIONS = {
        {"Create New Bill", "Scan items, discount, payment, invoice"},
        {"Search Product", "By ID or by name"},
        {"View Recent Bills", "Your invoices, newest first"},
        {"Logout", "Return to login"},
        {"My Sales Summary", "All saved invoices issued by you"},
        {"Export Invoices", "Save one or more of your invoices as text"},
        {"Update Customer", "Edit a customer's name or phone in MySQL"}
    };
    private static final String[][] BILL_OPTIONS = {
        {"Add item", "Product ID and quantity"},
        {"Change quantity", "Edit a line in the cart"},
        {"Remove item", "Delete a line from the cart"},
        {"Checkout", "Discount, payment and invoice"},
        {"Cancel bill", "Discard this cart"}
    };
    private static final int RECENT_BILL_COUNT = 10;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final ProductService productService;
    private final InventoryService inventoryService;
    private final BillingService billingService;
    private final CustomerService customerService;
    private final JdbcCatalog jdbcCatalog;
    private final AuditLog auditLog;

    /** Creates the cashier menu with the services it needs. */
    public CashierMenu(Scanner scanner, User user, SessionMonitor monitor, ProductService productService,
                       InventoryService inventoryService, BillingService billingService,
                       CustomerService customerService, AuditLog auditLog, JdbcCatalog jdbcCatalog) {
        super(scanner, user, monitor);
        this.productService = productService;
        this.inventoryService = inventoryService;
        this.billingService = billingService;
        this.customerService = customerService;
        this.jdbcCatalog = jdbcCatalog;
        this.auditLog = auditLog;
    }

    /** Shows the main cashier menu until the cashier logs out. */
    @Override
    public void show() {
        System.out.println("\nWelcome, " + currentUser.getUsername() + ". Access: " + currentUser.getAccessSummary());
        boolean running = true;
        while (running) {
            printMenu(currentUser.getMenuTitle(), MAIN_OPTIONS);
            switch (readChoice(1, MAIN_OPTIONS.length)) {
                case 1: createNewBill(); break;
                case 2: execute(new MenuAction() { public void run() throws Exception { searchProduct(); } }); break;
                case 3: execute(new MenuAction() { public void run() throws Exception { viewRecentBills(); } }); break;
                case 5: execute(new MenuAction() { public void run() throws Exception { showBillingSummary(); } }); break;
                case 6: execute(new MenuAction() { public void run() throws Exception { exportInvoice(); } }); break;
                case 7: execute(new MenuAction() { public void run() throws Exception { updateCustomer(); } }); break;
                default: {
                    auditLog.record(currentUser.getUsername(), "Logout");
                    running = false;
                break;
                }
            }
        }
    }

    // ------------------------------------------------------------------ billing

    private void createNewBill() {
        Cart cart = new Cart();
        enter("New Bill");
        boolean finished = false;
        while (!finished) {
            printCart(cart);
            printMenu("New Bill", BILL_OPTIONS);
            switch (readChoice(1, BILL_OPTIONS.length)) {
                case 1: execute(new MenuAction() { public void run() throws Exception { addItem(cart); } }); break;
                case 2: execute(new MenuAction() { public void run() throws Exception { changeQuantity(cart); } }); break;
                case 3: execute(new MenuAction() { public void run() throws Exception { removeItem(cart); } }); break;
                case 4: {
                    boolean[] billed = {false};
                    execute(new MenuAction() { public void run() throws Exception { billed[0] = checkout(cart); } });
                    finished = billed[0];
                break;
                }
                default: {
                    if (cart.isEmpty() || confirm("Discard this bill?")) {
                        info("Bill cancelled. No stock was changed.");
                        finished = true;
                    }
                break;
                }
            }
        }
        leave();
    }

    private void addItem(Cart cart) throws Exception {
        Product product = productService.searchById(input.readNonBlank("Product ID: ").toUpperCase());
        int quantity = input.readPositiveInt("Quantity: ");
        requireStock(product, quantityInCart(cart, product.getProductId()) + quantity);
        cart.addItem(product, quantity);
        success(quantity + " x " + product.getName() + " added.");
    }

    private void changeQuantity(Cart cart) throws Exception {
        if (cart.isEmpty()) {
            throw new InvalidInputException("The cart is empty.");
        }
        String id = input.readNonBlank("Product ID in cart: ").toUpperCase();
        Product product = productService.searchById(id);
        int quantity = input.readPositiveInt("New quantity: ");
        requireStock(product, quantity);
        cart.changeQuantity(id, quantity);
        success("Quantity of " + product.getName() + " is now " + quantity + ".");
    }

    private void removeItem(Cart cart) throws Exception {
        if (cart.isEmpty()) {
            throw new InvalidInputException("The cart is empty.");
        }
        String id = input.readNonBlank("Product ID to remove: ").toUpperCase();
        cart.removeItem(id);
        success("Item " + id + " removed.");
    }

    private boolean checkout(Cart cart) throws Exception {
        if (cart.isEmpty()) {
            throw new InvalidInputException("Cannot check out an empty cart.");
        }
        String customerId = chooseCustomer();
        Customer customer = CustomerService.WALK_IN_ID.equals(customerId)
                ? null : customerService.findById(customerId);
        Discount discount = chooseDiscount(customer);
        Payment payment = choosePayment();

        Bill bill = billingService.checkout(cart, currentUser.getUsername(), customerId, discount, payment);
        // BillingService saves the invoice before returning a successful checkout.
        if (!CustomerService.WALK_IN_ID.equals(customerId)) {
            customerService.linkBill(customerId, bill.getInvoiceNo());
        }
        auditLog.record(currentUser.getUsername(), "Bill " + bill.getInvoiceNo() + " total " + bill.getTotal());
        InvoicePrinter.print(bill);
        if (payment instanceof CashPayment) {
            CashPayment cash = (CashPayment) payment;
            if (cash.getChange().signum() > 0) {
                System.out.println("Change to return: Rs " + cash.getChange().toPlainString());
            }
        }
        cart.clear();
        return true;
    }

    private String chooseCustomer() throws Exception {
        String phone = input.readLine("Customer phone (blank = walk-in): ");
        if (phone.isEmpty()) {
            return CustomerService.WALK_IN_ID;
        }
        Customer customer = jdbcCatalog.findCustomerByPhone(phone);
        if (customer != null) {
            customer = customerService.remember(customer);
        } else {
            // A customer registered earlier in this session is not in MySQL until logout.
            customer = customerService.findByPhone(phone);
        }
        if (customer == null) {
            if (!confirm("No customer with this phone. Register a new customer?")) {
                return CustomerService.WALK_IN_ID;
            }
            customer = customerService.prepareCustomer(input.readNonBlank("Customer name: "), phone);
            jdbcCatalog.insertCustomer(customer);
            customerService.remember(customer);
            success("Customer " + customer.getName() + " registered.");
        } else {
            info("Customer: " + customer.getName());
        }
        return customer.getCustomerId();
    }

    private void updateCustomer() throws Exception {
        String phone = input.readNonBlank("Current customer phone: ");
        Customer current = jdbcCatalog.findCustomerByPhone(phone);
        if (current == null) {
            throw new InvalidInputException("No customer with phone " + phone + " was found.");
        }
        customerService.remember(current);
        info("Customer " + current.getCustomerId() + ": " + current.getName() + " / " + current.getPhone());
        String name = input.readLine("New name (blank keeps current): ");
        String newPhone = input.readLine("New phone (blank keeps current): ");
        if (name.isBlank()) name = current.getName();
        if (newPhone.isBlank()) newPhone = current.getPhone();
        if (name.isBlank()) throw new InvalidInputException("Customer name cannot be blank.");
        if (!newPhone.matches("\\d{10}")) throw new InvalidInputException("Phone must be exactly 10 digits.");
        if (name.equals(current.getName()) && newPhone.equals(current.getPhone())) {
            info("No customer details changed.");
            return;
        }

        Customer updated = new Customer(current.getCustomerId(), name, newPhone, current.getBillIds());
        Customer duplicate = customerService.findByPhone(newPhone);
        if (duplicate != null && !duplicate.getCustomerId().equals(current.getCustomerId())) {
            throw new InvalidInputException("A customer with phone " + newPhone + " already exists.");
        }
        jdbcCatalog.updateCustomer(updated);
        customerService.replaceCustomer(updated);
        auditLog.record(currentUser.getUsername(), "Customer updated: " + updated.getCustomerId());
        success("Customer details updated in MySQL.");
    }

    private Discount chooseDiscount(Customer customer) {
        System.out.println("Discount: 1) None  2) Percentage  3) Fixed amount");
        boolean rewardAvailable = customer != null && customer.earnsRewardOnNextPurchase();
        if (rewardAvailable) {
            System.out.println("  4) Loyalty reward - 10% off (every fifth purchase)");
        }
        int option = input.readInt("Option [1-" + (rewardAvailable ? 4 : 3) + "]: ",
                1, rewardAvailable ? 4 : 3);
        switch (option) {
            case 2: return new PercentageDiscount(input.readMoney("Discount percent: "));
            case 3: return new FixedDiscount(input.readMoney("Discount amount (Rs): "));
            case 4:
                success("Loyalty reward selected: 10% off this purchase.");
                return new PercentageDiscount(new BigDecimal("10"));
            default: return new FixedDiscount(BigDecimal.ZERO.setScale(2));
        }
    }

    private Payment choosePayment() {
        System.out.println("Payment: 1) Cash  2) UPI");
        if (input.readInt("Option [1-2]: ", 1, 2) == 1) {
            return new CashPayment(input.readMoney("Cash tendered (Rs): "));
        }
        return new UpiPayment(input.readNonBlank("UPI ID (example name@bank): "));
    }

    private void requireStock(Product product, int wanted) throws InsufficientStockException {
        if (product.getQuantity() < wanted) {
            throw new InsufficientStockException(product.getProductId(), wanted, product.getQuantity());
        }
    }

    private int quantityInCart(Cart cart, String productId) {
        for (CartItem item : cart.getItems()) {
            if (item.getProduct().getProductId().equals(productId)) {
                return item.getQuantity();
            }
        }
        return 0;
    }

    private void printCart(Cart cart) {
        System.out.println();
        if (cart.isEmpty()) {
            System.out.println("Cart is empty.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (CartItem item : cart.getItems()) {
            rows.add(new String[] {item.getProduct().getProductId(), item.getProduct().getName(),
                item.getProduct().getPrice().toPlainString(), String.valueOf(item.getQuantity()),
                item.getLineAmount().toPlainString()});
        }
        printTable(new String[] {"ID", "Item", "Price", "Qty", "Amount"}, rows);
        System.out.println("Running subtotal: Rs " + cart.getSubtotal().toPlainString());
    }

    // -------------------------------------------------------- search and history

    private void searchProduct() throws Exception {
        System.out.println("Search by: 1) Product ID  2) Name contains text");
        List<Product> found;
        if (input.readInt("Option [1-2]: ", 1, 2) == 1) {
            found = List.of(productService.searchById(input.readNonBlank("Product ID: ").toUpperCase()));
        } else {
            found = productService.searchByName(input.readNonBlank("Text in name: "));
        }
        if (found.isEmpty()) {
            info("No products found.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (Product p : found) {
            rows.add(new String[] {p.getProductId(), p.getName(), p.getCategory().name(),
                p.getPrice().toPlainString(), String.valueOf(p.getQuantity())});
        }
        printTable(new String[] {"ID", "Name", "Category", "Price", "In stock"}, rows);
    }

    private void viewRecentBills() throws Exception {
        List<Bill> bills = billingService.loadInvoiceHistory();
        long offset = 0;
        while (true) {
            List<Bill> recent = BillingSummary.recentBills(bills, currentUser.getUsername(), offset, RECENT_BILL_COUNT + 1);
            if (recent.isEmpty()) {
                info("You have not issued any bills yet.");
                return;
            }
            boolean hasNext = recent.size() > RECENT_BILL_COUNT;
            List<Bill> page = recent.subList(0, Math.min(RECENT_BILL_COUNT, recent.size()));
            List<String[]> rows = new ArrayList<>();
            for (Bill bill : page) {
                rows.add(new String[] {bill.getInvoiceNo(), bill.getDateTime().format(DATE_FORMAT),
                    bill.getCustomerId(), bill.getTotal().toPlainString(), bill.getPaymentMode()});
            }
            printTable(new String[] {"Invoice", "Date/time", "Customer", "Total", "Payment"}, rows);
            String prompt = hasNext ? "Invoice number to print (next = older, blank = back): "
                    : "Invoice number to print (blank = back): ";
            String invoiceNo = input.readLine(prompt);
            if (hasNext && invoiceNo.equalsIgnoreCase("next")) {
                offset += RECENT_BILL_COUNT;
                continue;
            }
            for (Bill bill : page) {
                if (bill.getInvoiceNo().equalsIgnoreCase(invoiceNo)) {
                    InvoicePrinter.print(bill);
                    return;
                }
            }
            if (!invoiceNo.isEmpty()) {
                error("Invoice " + invoiceNo + " is not on this page.");
            }
            return;
        }
    }

    private void showBillingSummary() throws Exception {
        BillingSummary summary = new BillingSummary(billingService.loadInvoiceHistory(), currentUser.getUsername());
        System.out.println("MY SALES SUMMARY (all saved invoices)");
        System.out.println("Bills: " + summary.getCount());
        System.out.println("Total: " + summary.getTotal().toPlainString());
        System.out.println("Discount: " + summary.getDiscount().toPlainString());
        System.out.println("Tax: " + summary.getTax().toPlainString());
        System.out.println("Payment modes: " + String.join(", ", summary.getPaymentModes()));
    }

    private void exportInvoice() throws Exception {
        List<String> numbers = InvoiceExporter.parseInvoiceNumbers(
                input.readNonBlank("Invoice numbers to export (comma or space separated): "));
        List<Bill> history = billingService.loadInvoiceHistory();
        List<Bill> selected = new ArrayList<>();
        for (String number : numbers) {
            Bill match = null;
            for (Bill bill : history) {
                if (bill.getInvoiceNo().equalsIgnoreCase(number)
                        && bill.getCashierName().equalsIgnoreCase(currentUser.getUsername())) {
                    match = bill;
                    break;
                }
            }
            if (match == null) {
                throw new InvalidInputException("No saved invoice " + number + " belongs to you.");
            }
            selected.add(match);
        }
        InvoiceExporter exporter = new InvoiceExporter(Path.of("exports"));
        for (Bill bill : selected) {
            try {
                success("Invoice exported: " + exporter.export(bill));
            } catch (IOException failure) {
                error("Could not export " + bill.getInvoiceNo() + ": " + failure.getMessage());
            }
        }
    }
}
