import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.FileAlreadyExistsException;
import java.time.LocalDateTime;
import java.util.List;
import model.*;
import service.*;

public class Ce4BillingTest {
    public static void main(String[] args) throws Exception {
        Product product = new Product("T1", "Milk", Category.DAIRY, new BigDecimal("100"), 5, 1);
        List<CartItem> lines = List.of(new CartItem(product, 1));
        Bill bill = new Bill("SM-0001", LocalDateTime.of(2026,12,8,10,0), "cashier", "WALK-IN",
                lines, new BigDecimal("100"), new BigDecimal("10"), new BigDecimal("4.50"), new BigDecimal("94.50"), "CASH");
        Bill other = new Bill("SM-0002", bill.getDateTime(), "other", "WALK-IN", lines,
                bill.getSubtotal(), bill.getDiscount(), bill.getTax(), bill.getTotal(), "CASH");
        BillingSummary summary = new BillingSummary(List.of(bill, other), " CASHIER ");
        check(summary.getCount() == 1, "Cashier isolation");
        check(summary.getTotal().toPlainString().equals("94.50"), "Exact total");
        check(summary.getTax().toPlainString().equals("4.50"), "Tax total");
        check(summary.getDiscount().toPlainString().equals("10.00"), "Discount total");
        check(new BillingSummary(List.of(bill), "nobody").getTotal().toPlainString().equals("0.00"), "Empty total");
        check(new BillingSummary(List.of(bill, other), "other").getCount() == 1, "Other cashier");
        try { new BillingSummary(List.of(), " "); throw new AssertionError("Blank cashier accepted"); }
        catch (IllegalArgumentException expected) { }
        Bill newer = new Bill("SM-0003", bill.getDateTime().plusMinutes(1), "cashier", "WALK-IN", lines,
                bill.getSubtotal(), bill.getDiscount(), bill.getTax(), bill.getTotal(), "UPI");
        Bill latest = new Bill("SM-0004", bill.getDateTime().plusMinutes(2), "cashier", "WALK-IN", lines,
                bill.getSubtotal(), bill.getDiscount(), bill.getTax(), bill.getTotal(), "CASH");
        List<Bill> history = List.of(bill, other, newer, latest);
        check(new BillingSummary(history, "cashier").getPaymentModes().equals(List.of("CASH", "UPI")),
                "Unique payment modes");
        check(BillingSummary.recentBills(history, "cashier", 0, 1).equals(List.of(latest)),
                "First page is newest");
        check(BillingSummary.recentBills(history, "cashier", 1, 2).equals(List.of(newer, bill)),
                "Second page stays in order and skips other cashiers");
        check(InvoiceExporter.parseInvoiceNumbers("sm-0003, SM-0001 SM-0003").equals(List.of("SM-0003", "SM-0001")),
                "Batch export accepts both delimiters and deduplicates in input order");
        try { InvoiceExporter.parseInvoiceNumbers("SM-0001, ../escape"); throw new AssertionError("Invalid token accepted"); }
        catch (IllegalArgumentException expected) { }
        Path folder = Files.createTempDirectory("supermart-ce4-");
        Path exported = null;
        try {
            InvoiceExporter exporter = new InvoiceExporter(folder);
            exported = exporter.export(bill);
            String text = Files.readString(exported);
            check(text.contains("SM-0001") && text.contains("94.50"), "Export contents");
            check(text.equals(ui.InvoicePrinter.format(bill)), "Console/export agreement");
            try { exporter.export(bill); throw new AssertionError("Overwritten export"); }
            catch (FileAlreadyExistsException expected) { }
            check(Files.readString(exported).equals(text), "Existing export preserved");
            Bill invalid = new Bill("../escape", bill.getDateTime(), "cashier", "WALK-IN", lines,
                    bill.getSubtotal(), bill.getDiscount(), bill.getTax(), bill.getTotal(), "CASH");
            try { exporter.export(invalid); throw new AssertionError("Unsafe filename accepted"); }
            catch (IllegalArgumentException expected) { }
            try { new InvoiceExporter(exported).export(other); throw new AssertionError("Invalid directory accepted"); }
            catch (java.io.IOException expected) { }
        } finally {
            if (exported != null) { Files.deleteIfExists(exported); }
            Files.deleteIfExists(folder);
        }
        System.out.println("PASS: CE4 summary, filtering, validation, export and failure checks.");
    }
    private static void check(boolean condition, String name) {
        if (!condition) { throw new AssertionError(name); }
    }
}
