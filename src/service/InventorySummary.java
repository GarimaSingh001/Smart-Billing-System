package service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import model.Product;
import util.Inventory;

/** Read-only summary utility that calculates stock counts, price extremes and total inventory value. */
public class InventorySummary {

    private final Inventory inventory;

    /** Creates an inventory summary utility backed by the given inventory. */
    public InventorySummary(Inventory inventory) {
        if (inventory == null) {
            throw new IllegalArgumentException("Inventory cannot be null.");
        }
        this.inventory = inventory;
    }

    /** Returns the total number of distinct products in the inventory. */
    public int getTotalProductCount() {
        List<Product> products = inventory.getAll();
        return products.size();
    }

    /** Calculates the total quantity of stock units across all products. */
    public int getTotalStockQuantity() {
        List<Product> products = inventory.getAll();
        int totalQuantity = 0;
        for (int i = 0; i < products.size(); i++) {
            Product product = products.get(i);
            totalQuantity += product.getQuantity();
        }
        return totalQuantity;
    }

    /** Finds and returns the cheapest product, or null if the inventory is empty. */
    public Product findCheapestProduct() {
        List<Product> products = inventory.getAll();
        if (products.isEmpty()) {
            return null;
        }
        Product cheapest = products.get(0);
        for (int i = 1; i < products.size(); i++) {
            Product current = products.get(i);
            if (current.getPrice().compareTo(cheapest.getPrice()) < 0) {
                cheapest = current;
            }
        }
        return cheapest;
    }

    /** Finds and returns the most expensive product, or null if the inventory is empty. */
    public Product findMostExpensiveProduct() {
        List<Product> products = inventory.getAll();
        if (products.isEmpty()) {
            return null;
        }
        Product mostExpensive = products.get(0);
        for (int i = 1; i < products.size(); i++) {
            Product current = products.get(i);
            if (current.getPrice().compareTo(mostExpensive.getPrice()) > 0) {
                mostExpensive = current;
            }
        }
        return mostExpensive;
    }

    /** Calculates the total monetary value (price x quantity) of all inventory stock. */
    public BigDecimal getTotalInventoryValue() {
        List<Product> products = inventory.getAll();
        BigDecimal totalValue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (int i = 0; i < products.size(); i++) {
            Product product = products.get(i);
            BigDecimal itemValue = product.getPrice().multiply(BigDecimal.valueOf(product.getQuantity()));
            totalValue = totalValue.add(itemValue);
        }
        return totalValue.setScale(2, RoundingMode.HALF_UP);
    }

    /** Builds a formatted multi-line summary of current inventory metrics. */
    public String getSummaryReport() {
        int productCount = getTotalProductCount();
        int totalUnits = getTotalStockQuantity();
        BigDecimal totalValue = getTotalInventoryValue();
        Product cheapest = findCheapestProduct();
        Product mostExpensive = findMostExpensiveProduct();

        StringBuilder report = new StringBuilder();
        report.append("Inventory Summary\n");
        report.append("Total Products      : ").append(productCount).append("\n");
        report.append("Total Stock Units   : ").append(totalUnits).append("\n");
        report.append("Total Stock Value   : Rs ").append(totalValue.toPlainString()).append("\n");
        if (cheapest != null) {
            report.append("Cheapest Product    : ").append(cheapest.getName())
                    .append(" (Rs ").append(cheapest.getPrice().toPlainString()).append(")\n");
        } else {
            report.append("Cheapest Product    : None\n");
        }
        if (mostExpensive != null) {
            report.append("Most Expensive Item : ").append(mostExpensive.getName())
                    .append(" (Rs ").append(mostExpensive.getPrice().toPlainString()).append(")");
        } else {
            report.append("Most Expensive Item : None");
        }
        return report.toString();
    }
}
