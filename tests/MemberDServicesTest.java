import exception.InvalidInputException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import model.Bill;
import model.CartItem;
import model.Category;
import model.Customer;
import model.Product;
import service.CustomerService;
import service.SalesReport;

/** Checks customer operations and sales reporting independently of storage. */
public final class MemberDServicesTest {
    private static int passed;
    private static int failed;

    private MemberDServicesTest() { }

    public static void main(String[] args) throws InvalidInputException {
        testCustomerService();
        testSalesReport();
        System.out.println("\nPassed: " + passed + "  Failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void testCustomerService() {
        CustomerService service = new CustomerService(new ArrayList<>());
        try {
            Customer customer = service.addCustomer("Simran", "9812345678");
            check("first customer id is C001", customer.getCustomerId().equals("C001"));
            service.linkBill("C001", "SM-0009");
            check("bill links to customer", customer.getBillIds().contains("SM-0009"));
        } catch (InvalidInputException failure) {
            check("customer setup succeeds", false);
        }
        try {
            service.addCustomer("Other", "9812345678");
            check("duplicate phone is rejected", false);
        } catch (InvalidInputException expected) {
            check("duplicate phone is rejected", true);
        }
        try {
            service.addCustomer("Bad", "12ab");
            check("invalid phone is rejected", false);
        } catch (InvalidInputException expected) {
            check("invalid phone is rejected", true);
        }
    }

    private static void testSalesReport() throws InvalidInputException {
        Product rice = new Product("P1", "Rice", Category.GROCERY, new BigDecimal("50.00"), 10, 5);
        Bill bill = new Bill("SM-0001", LocalDateTime.of(2026, 11, 20, 10, 30), "cashier", "WALK-IN",
                List.of(new CartItem(rice, 2)), new BigDecimal("100.00"), BigDecimal.ZERO,
                new BigDecimal("5.00"), new BigDecimal("105.00"), "CASH");
        SalesReport report = new SalesReport(List.of(bill));
        check("report counts bills", report.getBillCount() == 1);
        check("report sums invoice totals", report.getTotalSales().compareTo(new BigDecimal("105.00")) == 0);
        check("report ranks units sold", report.getBestSellingProducts(1).get(0).getValue() == 2);
        check("report groups sales by day", report.getSalesPerDay().size() == 1);
        check("report finds no low stock for this product", report.getLowStockAlerts(List.of(rice)).isEmpty());
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) {
            passed++;
        } else {
            failed++;
        }
    }
}
