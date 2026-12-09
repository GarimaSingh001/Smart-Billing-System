package repository;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import model.Bill;

/** Stores complete invoice snapshots in embedded H2. */
public final class JdbcBillRepository extends BillRepository {
    private static final String INSERT = "INSERT INTO invoices (invoice_no, snapshot) VALUES (?, ?)";
    private final String url;

    public JdbcBillRepository(String url, BillRepository legacy) throws IOException {
        this.url = url;
        try (Connection connection = connect(); Statement sql = connection.createStatement()) {
            sql.executeUpdate("CREATE TABLE IF NOT EXISTS invoices "
                    + "(invoice_no VARCHAR(100) PRIMARY KEY, snapshot CLOB NOT NULL)");
            sql.executeUpdate("CREATE TABLE IF NOT EXISTS invoice_migration (id INT PRIMARY KEY)");
            connection.setAutoCommit(false);
            // Claim the import using a primary key. The marker and invoices commit together.
            try (ResultSet marker = sql.executeQuery("SELECT id FROM invoice_migration WHERE id = 1")) {
                if (marker.next()) {
                    connection.commit();
                    return;
                }
            }
            try {
                sql.executeUpdate("INSERT INTO invoice_migration (id) VALUES (1)");
                List<Bill> previous = legacy.loadAll();
                if (!legacy.getWarnings().isEmpty()) {
                    throw new IOException("Repair malformed legacy invoice rows before JDBC import.");
                }
                try (PreparedStatement insert = connection.prepareStatement(INSERT)) {
                    for (Bill bill : previous) {
                        insert(insert, bill);
                    }
                }
                connection.commit();
            } catch (IOException | SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        } catch (SQLException failure) {
            throw new IOException("Could not initialize JDBC invoice storage: " + failure.getMessage(), failure);
        }
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url, "sa", "");
    }

    @Override
    public List<Bill> loadAll() throws IOException {
        List<Bill> bills = new ArrayList<>();
        try (Connection connection = connect();
             PreparedStatement select = connection.prepareStatement(
                     "SELECT invoice_no, snapshot FROM invoices ORDER BY invoice_no");
             ResultSet rows = select.executeQuery()) {
            while (rows.next()) {
                Bill bill = Bill.fromCsv(rows.getString("snapshot"));
                if (!bill.getInvoiceNo().equals(rows.getString("invoice_no"))) {
                    throw new IOException("Invoice number does not match its JDBC snapshot.");
                }
                bills.add(bill);
            }
        } catch (SQLException | IllegalArgumentException failure) {
            throw new IOException("Could not read JDBC invoices: " + failure.getMessage(), failure);
        }
        return bills;
    }

    @Override
    public void appendBill(Bill bill) throws IOException {
        try (Connection connection = connect(); PreparedStatement insert = connection.prepareStatement(INSERT)) {
            insert(insert, bill);
        } catch (SQLException failure) {
            throw new IOException("Could not save JDBC invoice: " + failure.getMessage(), failure);
        }
    }

    @Override
    public void saveNewBill(Bill bill) throws IOException {
        appendBill(bill);
    }

    @Override
    public void saveAll(List<Bill> bills) throws IOException {
        try (Connection connection = connect();
             PreparedStatement delete = connection.prepareStatement("DELETE FROM invoices");
             PreparedStatement insert = connection.prepareStatement(INSERT)) {
            connection.setAutoCommit(false);
            try {
                delete.executeUpdate();
                for (Bill bill : bills) {
                    insert(insert, bill);
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        } catch (SQLException failure) {
            throw new IOException("Could not replace JDBC invoices: " + failure.getMessage(), failure);
        }
    }

    private static void insert(PreparedStatement insert, Bill bill) throws SQLException {
        insert.setString(1, bill.getInvoiceNo());
        insert.setString(2, bill.toCsv());
        insert.executeUpdate();
    }

    private static void rollback(Connection connection, Exception failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }
}
