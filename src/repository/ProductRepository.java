package repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Properties;
import model.Category;
import model.PerishableProduct;
import model.Product;

/** Stores the product catalog in XML, including optional expiry dates. */
public class ProductRepository extends PropertiesFileRepository<Product> {
    public ProductRepository() { this("data/products.xml"); }
    public ProductRepository(String path) { super(path); }

    @Override
    protected Product readRecord(Properties fields, String key) {
        String id = required(fields, key + "id");
        String name = required(fields, key + "name");
        Category category = Category.valueOf(required(fields, key + "category"));
        BigDecimal price = new BigDecimal(required(fields, key + "price"));
        int quantity = Integer.parseInt(required(fields, key + "quantity"));
        int reorder = Integer.parseInt(required(fields, key + "reorder"));
        String expiry = fields.getProperty(key + "expiry");
        if (expiry != null) {
            return new PerishableProduct(id, name, category, price, quantity, reorder, LocalDate.parse(expiry));
        }
        return new Product(id, name, category, price, quantity, reorder);
    }

    @Override
    protected void writeRecord(Properties fields, String key, Product product) {
        fields.setProperty(key + "id", product.getProductId());
        fields.setProperty(key + "name", product.getName());
        fields.setProperty(key + "category", product.getCategory().name());
        fields.setProperty(key + "price", product.getPrice().toPlainString());
        fields.setProperty(key + "quantity", Integer.toString(product.getQuantity()));
        fields.setProperty(key + "reorder", Integer.toString(product.getReorderLevel()));
        if (product instanceof PerishableProduct) {
            fields.setProperty(key + "expiry", ((PerishableProduct) product).getExpiryDate().toString());
        }
    }
}
