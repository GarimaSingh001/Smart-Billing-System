package service;

import exception.InvalidInputException;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import model.Product;
import model.PerishableProduct;

/** Validated UTF-8 CSV import and export for the product catalog. */
public final class ProductCsvService {
    private static final String HEADER = "product_id,name,category,price,quantity,reorder_level,expiry_date";

    private final ProductService products;

    public ProductCsvService(ProductService products) {
        if (products == null) {
            throw new IllegalArgumentException("Product service is required.");
        }
        this.products = products;
    }

    /** Writes the current catalog as UTF-8 CSV, creating parent directories when needed. */
    public void exportTo(Path file) throws IOException {
        Path target = file.toAbsolutePath().normalize();
        Path parent = target.getParent();
        if (parent != null) Files.createDirectories(parent);
        try (BufferedWriter writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            writer.write(HEADER);
            writer.newLine();
            List<Product> snapshot = products.catalogSnapshot();
            snapshot.sort(Comparator.comparing(Product::getProductId, String.CASE_INSENSITIVE_ORDER));
            for (Product product : snapshot) {
                String row = product.toCsv();
                writer.write(product instanceof PerishableProduct ? row : row + ",");
                writer.newLine();
            }
        }
    }

    /** Validates the entire file before adding any product; malformed rows never partially import. */
    public int importFrom(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        List<Product> parsed = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Product existing : products.catalogSnapshot()) {
            ids.add(existing.getProductId().trim().toUpperCase(Locale.ROOT));
        }
        for (int index = 0; index < lines.size(); index++) {
            String line = lines.get(index);
            if (index == 0 && line.startsWith("\uFEFF")) line = line.substring(1);
            if (line.isBlank()) continue;
            if (index == 0 && line.trim().equalsIgnoreCase(HEADER)) continue;
            Product product;
            try {
                product = Product.fromCsv(line);
                String key = product.getProductId().trim().toUpperCase(Locale.ROOT);
                if (!ids.add(key)) throw new IllegalArgumentException("Duplicate product ID: " + product.getProductId());
            } catch (IllegalArgumentException failure) {
                throw new IOException("Invalid product CSV at line " + (index + 1) + ": " + failure.getMessage(), failure);
            }
            parsed.add(product);
        }
        try {
            for (Product product : parsed) products.addProduct(product);
        } catch (InvalidInputException failure) {
            throw new IOException("Catalog rejected CSV import: " + failure.getMessage(), failure);
        }
        return parsed.size();
    }
}
