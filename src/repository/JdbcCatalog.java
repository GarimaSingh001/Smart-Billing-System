package repository;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import model.Category;
import model.Customer;
import model.InventoryMovement;
import model.PerishableProduct;
import model.Product;
import model.Role;
import model.User;

/** MySQL storage for the user, product and customer catalogs. */
public final class JdbcCatalog {
    private final String url;
    private final String username;
    private final String password;
    private final Table<User> users;
    private final Table<Product> products;
    private final Table<Customer> customers;

    public JdbcCatalog(String url, String username, String password) {
        this.url = url;
        this.username = username;
        this.password = password;
        users = new Table<>("users",
                "SELECT user_id, username, password_hash, role FROM users ORDER BY user_id",
                "INSERT INTO users (user_id, username, password_hash, role) VALUES (?, ?, ?, ?)",
                row -> User.create(row.getString("user_id"), row.getString("username"),
                        row.getString("password_hash"), Role.valueOf(row.getString("role"))),
                (insert, user) -> {
                    insert.setString(1, user.getUserId());
                    insert.setString(2, user.getUsername());
                    insert.setString(3, user.getPasswordHash());
                    insert.setString(4, user.getRole().name());
                });
        products = new Table<>("products",
                "SELECT product_id, name, category, price, quantity, reorder_level, expiry_date "
                        + "FROM products ORDER BY product_id",
                "INSERT INTO products (product_id, name, category, price, quantity, reorder_level, expiry_date) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                JdbcCatalog::readProduct, JdbcCatalog::bindProduct);
        customers = new Table<>("customers",
                "SELECT customer_id, name, phone, invoice_ids FROM customers ORDER BY customer_id",
                "INSERT INTO customers (customer_id, name, phone, invoice_ids) VALUES (?, ?, ?, ?)",
                row -> {
                    String invoiceIds = row.getString("invoice_ids");
                    return new Customer(row.getString("customer_id"), row.getString("name"), row.getString("phone"),
                            invoiceIds.isEmpty() ? List.of() : List.of(invoiceIds.split("\n", -1)));
                },
                (insert, customer) -> {
                    insert.setString(1, customer.getCustomerId());
                    insert.setString(2, customer.getName());
                    insert.setString(3, customer.getPhone());
                    insert.setString(4, String.join("\n", customer.getBillIds()));
                });
    }

    public Repository<User> users() { return users; }
    public Repository<Product> products() { return products; }
    public Repository<Customer> customers() { return customers; }

    /** Reads products in one category using a bound SQL parameter and typed row mapping. */
    public List<Product> findProductsByCategory(Category category) throws IOException {
        if (category == null) throw new IllegalArgumentException("Choose a product category.");
        String sql = "SELECT product_id, name, category, price, quantity, reorder_level, expiry_date "
                + "FROM products WHERE category = ? ORDER BY product_id";
        List<Product> result = new ArrayList<>();
        try (Connection connection = connect();
             PreparedStatement select = connection.prepareStatement(sql)) {
            select.setString(1, category.name());
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) result.add(readProduct(rows));
            }
            return result;
        } catch (SQLException | RuntimeException failure) {
            throw new IOException("Could not search MySQL products by category: " + failure.getMessage(), failure);
        }
    }

    /** Finds one customer by phone using a bound parameter; returns null when no row matches. */
    public Customer findCustomerByPhone(String phone) throws IOException {
        if (phone == null || phone.isBlank()) throw new IllegalArgumentException("Phone number is required.");
        String sql = "SELECT customer_id, name, phone, invoice_ids FROM customers WHERE phone = ?";
        try (Connection connection = connect();
             PreparedStatement select = connection.prepareStatement(sql)) {
            select.setString(1, phone.trim());
            try (ResultSet rows = select.executeQuery()) {
                return rows.next() ? readCustomer(rows) : null;
            }
        } catch (SQLException | RuntimeException failure) {
            throw new IOException("Could not search MySQL customers by phone: " + failure.getMessage(), failure);
        }
    }

    /** Returns the newest inventory movements, limited to a positive number of rows. */
    public List<InventoryMovement> loadRecentInventoryMovements(int limit) throws IOException {
        if (limit <= 0) throw new IllegalArgumentException("Movement limit must be positive.");
        String sql = "SELECT product_id, movement_type, quantity_change, quantity_after, reference_id, occurred_at "
                + "FROM inventory_movements ORDER BY movement_id DESC LIMIT ?";
        List<InventoryMovement> result = new ArrayList<>();
        try (Connection connection = connect();
             PreparedStatement select = connection.prepareStatement(sql)) {
            select.setInt(1, limit);
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) {
                    result.add(new InventoryMovement(rows.getString("product_id"),
                            rows.getString("movement_type"), rows.getInt("quantity_change"),
                            rows.getInt("quantity_after"), rows.getString("reference_id"),
                            rows.getObject("occurred_at", java.time.LocalDateTime.class)));
                }
            }
            return result;
        } catch (SQLException | RuntimeException failure) {
            throw new IOException("Could not load MySQL inventory history: " + failure.getMessage(), failure);
        }
    }

    /** Inserts a newly registered customer with bound values. */
    public void insertCustomer(Customer customer) throws IOException {
        if (customer == null) throw new IllegalArgumentException("Customer is required.");
        String sql = "INSERT INTO customers (customer_id, name, phone, invoice_ids) VALUES (?, ?, ?, ?)";
        try (Connection connection = connect();
             PreparedStatement insert = connection.prepareStatement(sql)) {
            insert.setString(1, customer.getCustomerId());
            insert.setString(2, customer.getName());
            insert.setString(3, customer.getPhone());
            insert.setString(4, String.join("\n", customer.getBillIds()));
            int inserted = insert.executeUpdate();
            if (inserted != 1) throw new SQLException("Expected one inserted customer row, got " + inserted);
        } catch (SQLException failure) {
            throw new IOException("Could not register customer in MySQL: " + failure.getMessage(), failure);
        }
    }

    /** Updates a customer's name and phone by ID with bound values. */
    public void updateCustomer(Customer customer) throws IOException {
        if (customer == null) throw new IllegalArgumentException("Customer is required.");
        String sql = "UPDATE customers SET name = ?, phone = ?, invoice_ids = ? WHERE customer_id = ?";
        try (Connection connection = connect();
             PreparedStatement update = connection.prepareStatement(sql)) {
            update.setString(1, customer.getName());
            update.setString(2, customer.getPhone());
            update.setString(3, String.join("\n", customer.getBillIds()));
            update.setString(4, customer.getCustomerId());
            int updated = update.executeUpdate();
            if (updated != 1) throw new SQLException("Expected one updated customer row, got " + updated);
        } catch (SQLException failure) {
            throw new IOException("Could not update customer in MySQL: " + failure.getMessage(), failure);
        }
    }

    private static Customer readCustomer(ResultSet row) throws SQLException {
        String invoiceIds = row.getString("invoice_ids");
        List<String> ids = invoiceIds == null || invoiceIds.isEmpty()
                ? List.of() : List.of(invoiceIds.split("\\n", -1));
        return new Customer(row.getString("customer_id"), row.getString("name"), row.getString("phone"), ids);
    }

    /** Saves all three catalogs in one transaction, without touching saved invoices. */
    public void saveAll(List<User> accounts, List<Product> inventory, List<Customer> clients) throws IOException {
        saveAll(accounts, inventory, clients, List.of());
    }

    /** Saves catalog snapshots and their pending stock movements in one transaction. */
    public void saveAll(List<User> accounts, List<Product> inventory, List<Customer> clients,
                        List<InventoryMovement> movements) throws IOException {
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try {
                users.replace(connection, accounts);
                products.replace(connection, inventory);
                customers.replace(connection, clients);
                insertMovements(connection, movements);
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        } catch (SQLException failure) {
            throw new IOException("Could not save the MySQL catalogs: " + failure.getMessage(), failure);
        }
    }

    private static void insertMovements(Connection connection, List<InventoryMovement> movements)
            throws SQLException {
        if (movements == null || movements.isEmpty()) return;
        String sql = "INSERT INTO inventory_movements "
                + "(product_id, movement_type, quantity_change, quantity_after, reference_id, occurred_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(sql)) {
            for (InventoryMovement movement : movements) {
                insert.setString(1, movement.getProductId());
                insert.setString(2, movement.getMovementType());
                insert.setInt(3, movement.getQuantityChange());
                insert.setInt(4, movement.getQuantityAfter());
                insert.setString(5, movement.getReferenceId());
                insert.setObject(6, movement.getOccurredAt());
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private static Product readProduct(ResultSet row) throws SQLException {
        String id = row.getString("product_id");
        String name = row.getString("name");
        Category category = Category.valueOf(row.getString("category"));
        int quantity = row.getInt("quantity");
        int reorder = row.getInt("reorder_level");
        LocalDate expiry = row.getObject("expiry_date", LocalDate.class);
        if (expiry != null) {
            return new PerishableProduct(id, name, category, row.getBigDecimal("price"), quantity, reorder, expiry);
        }
        return new Product(id, name, category, row.getBigDecimal("price"), quantity, reorder);
    }

    private static void bindProduct(PreparedStatement insert, Product product) throws SQLException {
        insert.setString(1, product.getProductId());
        insert.setString(2, product.getName());
        insert.setString(3, product.getCategory().name());
        insert.setBigDecimal(4, product.getPrice());
        insert.setInt(5, product.getQuantity());
        insert.setInt(6, product.getReorderLevel());
        LocalDate expiry = product instanceof PerishableProduct
                ? ((PerishableProduct) product).getExpiryDate() : null;
        insert.setObject(7, expiry);
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    private static void rollback(Connection connection, Exception failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    private interface ReadRow<T> {
        T read(ResultSet row) throws SQLException;
    }

    private interface BindRow<T> {
        void bind(PreparedStatement statement, T item) throws SQLException;
    }

    private final class Table<T> implements Repository<T> {
        private final String tableName;
        private final String selectSql;
        private final String insertSql;
        private final ReadRow<T> reader;
        private final BindRow<T> binder;

        private Table(String tableName, String selectSql, String insertSql, ReadRow<T> reader, BindRow<T> binder) {
            this.tableName = tableName;
            this.selectSql = selectSql;
            this.insertSql = insertSql;
            this.reader = reader;
            this.binder = binder;
        }

        @Override
        public List<T> loadAll() throws IOException {
            List<T> result = new ArrayList<>();
            try (Connection connection = connect();
                 PreparedStatement select = connection.prepareStatement(selectSql);
                 ResultSet rows = select.executeQuery()) {
                while (rows.next()) {
                    result.add(reader.read(rows));
                }
                return result;
            } catch (SQLException | RuntimeException failure) {
                throw new IOException("Could not load MySQL " + tableName + ": " + failure.getMessage(), failure);
            }
        }

        @Override
        public void saveAll(List<T> items) throws IOException {
            try (Connection connection = connect()) {
                connection.setAutoCommit(false);
                try {
                    replace(connection, items);
                    connection.commit();
                } catch (SQLException | RuntimeException failure) {
                    rollback(connection, failure);
                    throw failure;
                }
            } catch (SQLException failure) {
                throw new IOException("Could not save MySQL " + tableName + ": " + failure.getMessage(), failure);
            }
        }

        private void replace(Connection connection, List<T> items) throws SQLException {
            // tableName comes only from the three fixed definitions in the constructor.
            try (Statement delete = connection.createStatement();
                 PreparedStatement insert = connection.prepareStatement(insertSql)) {
                delete.executeUpdate("DELETE FROM " + tableName);
                for (T item : items) {
                    binder.bind(insert, item);
                    insert.addBatch();
                }
                insert.executeBatch();
            }
        }
    }
}
