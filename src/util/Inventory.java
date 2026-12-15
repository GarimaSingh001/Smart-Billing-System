package util;

import exception.InsufficientStockException;
import exception.InvalidInputException;
import exception.ProductNotFoundException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;
import model.InventoryMovement;
import model.Product;

/** In-memory inventory catalog storing and managing products by their unique IDs. */
public class Inventory {

    private final Map<String, Product> products;
    private final List<InventoryMovement> pendingMovements = new ArrayList<>();

    /** Creates an empty inventory catalog. */
    public Inventory() {
        this.products = new HashMap<>();
    }

    /** Adds or replaces a product in the inventory. */
    public void addProduct(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("Product cannot be null.");
        }
        products.put(key(product.getProductId()), product);
    }

    /** Finds a product by its ID, throwing ProductNotFoundException if absent. */
    public Product findById(String id) throws ProductNotFoundException {
        if (id == null || id.isBlank()) {
            throw new ProductNotFoundException(id == null ? "null" : id.trim());
        }
        Product product = products.get(key(id));
        if (product == null) {
            throw new ProductNotFoundException(id.trim());
        }
        return product;
    }

    /** Returns true if a product with the specified ID exists in the inventory. */
    public boolean exists(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        return products.containsKey(key(id));
    }

    /** Returns an independent copy of all products currently in the inventory. */
    public List<Product> getAll() {
        return new ArrayList<>(products.values());
    }

    /** Queues a movement for the next catalog checkpoint after stock has changed. */
    public void recordMovement(Product product, String type, int quantityChange, String referenceId) {
        if (product == null) throw new IllegalArgumentException("Movement product is required.");
        Product current = products.get(key(product.getProductId()));
        if (current == null) throw new IllegalArgumentException("Movement product is not in this inventory.");
        if (current != product) throw new IllegalArgumentException("Movement product is not in this inventory.");
        pendingMovements.add(new InventoryMovement(current.getProductId(), type, quantityChange,
                current.getQuantity(), referenceId, LocalDateTime.now()));
    }

    /** Returns a copy of movements waiting to be committed with the catalog. */
    public List<InventoryMovement> getPendingMovements() {
        return new ArrayList<>(pendingMovements);
    }

    /** Clears queued movements only after the catalog transaction commits. */
    public void clearPendingMovements() {
        pendingMovements.clear();
    }

    /** Reduces the stock of a product, throwing an exception if quantity is invalid or stock is insufficient. */
    public void reduceStock(String id, int qty) throws InsufficientStockException, ProductNotFoundException {
        if (qty <= 0) {
            throw new IllegalArgumentException("Quantity to reduce must be greater than zero, got: " + qty);
        }
        Product product = findById(id);
        int current = product.getQuantity();
        if (qty > current) {
            throw new InsufficientStockException(product.getProductId(), qty, current);
        }
        product.setQuantity(current - qty);
    }

    /** Adds stock to an existing product, throwing an exception if quantity is non-positive or product is missing. */
    public void addStock(String id, int qty) throws ProductNotFoundException, InvalidInputException {
        if (qty <= 0) {
            throw new InvalidInputException("Quantity to add must be greater than zero, got: " + qty);
        }
        Product product = findById(id);
        long total = (long) product.getQuantity() + qty;
        if (total > Integer.MAX_VALUE) {
            throw new InvalidInputException("Stock quantity exceeds the supported limit.");
        }
        product.setQuantity((int) total);
    }

    /** Removes an existing product using the same ID rules as lookup. */
    public void removeProduct(String id) throws ProductNotFoundException {
        Product product = findById(id);
        products.remove(key(product.getProductId()));
    }

    private String key(String id) {
        return id.trim().toUpperCase(java.util.Locale.ROOT);
    }
}
