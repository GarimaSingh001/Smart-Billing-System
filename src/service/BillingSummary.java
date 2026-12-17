package service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import model.Bill;

/** Immutable summary of one cashier's saved invoices; never changes sales data. */
public final class BillingSummary {
    private final int count;
    private final BigDecimal total;
    private final BigDecimal tax;
    private final List<String> paymentModes;
    private final PaymentBreakdown breakdown;

    public BillingSummary(Collection<Bill> bills, String cashier) {
        Objects.requireNonNull(bills, "Missing invoices");
        if (cashier == null || cashier.trim().isEmpty()) {
            throw new IllegalArgumentException("Cashier is required.");
        }
        List<Bill> selected = bills.stream()
                .filter(bill -> bill.getCashierName().equalsIgnoreCase(cashier.trim()))
                .collect(Collectors.toList());
        count = selected.size();
        breakdown = new PaymentBreakdown(selected);
        paymentModes = selected.stream().map(Bill::getPaymentMode).distinct().sorted().toList();
        total = selected.stream().map(Bill::getTotal).reduce(new BigDecimal("0.00"), BigDecimal::add);
        tax = selected.stream().map(Bill::getTax).reduce(new BigDecimal("0.00"), BigDecimal::add);
    }

    /** Retrieves one page of a cashier's invoice history, newest first. */
    public static List<Bill> recentBills(Collection<Bill> bills, String cashier, long offset, int pageSize) {
        return bills.stream()
                .filter(bill -> bill.getCashierName().equalsIgnoreCase(cashier))
                .sorted(Comparator.comparing(Bill::getDateTime).reversed().thenComparing(Bill::getInvoiceNo))
                .skip(offset)
                .limit(pageSize)
                .toList();
    }

    public List<String> getPaymentModes() { return paymentModes; }
    public PaymentBreakdown getBreakdown() { return breakdown; }

    public int getCount() { return count; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getTax() { return tax; }
}
