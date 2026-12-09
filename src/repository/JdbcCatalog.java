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

    /** Saves all three catalogs in one transaction, without touching saved invoices. */
    public void saveAll(List<User> accounts, List<Product> inventory, List<Customer> clients) throws IOException {
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try {
                users.replace(connection, accounts);
                products.replace(connection, inventory);
                customers.replace(connection, clients);
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        } catch (SQLException failure) {
            throw new IOException("Could not save the MySQL catalogs: " + failure.getMessage(), failure);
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
