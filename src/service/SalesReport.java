package service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Comparator;
import java.util.stream.Collectors;
import model.Bill;
import model.CartItem;
import model.Product;

/** Summaries over a list of saved bills. */
public class SalesReport {
    private final List<Bill> bills;

    /** Creates a report over the given bills. */
    public SalesReport(List<Bill> bills) {
        this.bills = new ArrayList<>(bills);
    }

    /** Returns the number of bills. */
    public int getBillCount() {
        return bills.size();
    }

    /** Returns the sum of all bill totals. */
    public BigDecimal getTotalSales() {
        return bills.stream()
                .map(Bill::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** Returns the top N products by units sold (name to units), highest first. */
    public List<Map.Entry<String, Integer>> getBestSellingProducts(int topN) {
        if (topN <= 0) return new ArrayList<>();
        Map<String, Integer> units = bills.stream()
                .flatMap(bill -> bill.getItems().stream())
                .collect(Collectors.groupingBy(item -> item.getProduct().getName(),
                        Collectors.summingInt(CartItem::getQuantity)));
        return units.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(topN)
                .collect(Collectors.toList());
    }

    /** Returns customer IDs ranked by total spending, highest first. */
    public List<Map.Entry<String, BigDecimal>> getTopCustomers(int topN) {
        if (topN <= 0) return new ArrayList<>();
        Map<String, BigDecimal> totals = bills.stream()
                .filter(bill -> !CustomerService.WALK_IN_ID.equals(bill.getCustomerId()))
                .collect(Collectors.groupingBy(
                Bill::getCustomerId,
                Collectors.reducing(BigDecimal.ZERO, Bill::getTotal, BigDecimal::add)));
        return totals.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, BigDecimal>, BigDecimal>comparing(Map.Entry::getValue)
                        .reversed().thenComparing(Map.Entry::getKey))
                .limit(topN)
                .collect(Collectors.toList());
    }

    /** Returns total sales for each day, in date order. */
    public Map<LocalDate, BigDecimal> getSalesPerDay() {
        Map<LocalDate, BigDecimal> perDay = bills.stream().collect(Collectors.groupingBy(
                bill -> bill.getDateTime().toLocalDate(), TreeMap::new,
                Collectors.mapping(Bill::getTotal,
                        Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))));
        perDay.replaceAll((day, total) -> total.setScale(2, RoundingMode.HALF_UP));
        return perDay;
    }

    /** Returns products at or below their reorder level. */
    public List<Product> getLowStockAlerts(List<Product> products) {
        if (products == null) return new ArrayList<>();
        return products.stream().filter(Product::isLowStock).collect(Collectors.toList());
    }
}
