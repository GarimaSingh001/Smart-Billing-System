package service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import model.Bill;

/** Totals for the invoices selected by BillingSummary, ordered by payment mode. */
public final class PaymentBreakdown {
    private final Map<String, BigDecimal> totals;

    public PaymentBreakdown(Collection<Bill> bills) {
        totals = bills.stream().collect(Collectors.toMap(
                Bill::getPaymentMode, Bill::getTotal, BigDecimal::add, TreeMap::new));
    }

    public BigDecimal totalFor(String mode) {
        return totals.getOrDefault(mode, new BigDecimal("0.00"));
    }

    public String format() {
        if (totals.isEmpty()) {
            return "No payments yet";
        }
        return totals.entrySet().stream()
                .map(entry -> entry.getKey() + " Rs. " + entry.getValue().toPlainString())
                .collect(Collectors.joining(" | "));
    }
}
