package repository;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import model.Bill;

/** Stores complete invoice snapshots in MySQL. */
public final class JdbcBillRepository implements BillRepository {
    private static final String INSERT = "INSERT INTO invoices (invoice_no, snapshot) VALUES (?, ?)";
    private final String url;
    private final String username;
    private final String password;

    public JdbcBillRepository(String url, String username, String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url, username, password);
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
    public int getLastInvoiceNumber() throws IOException {
        int max = 0;
        for (Bill bill : loadAll()) {
            String number = bill.getInvoiceNo();
            int dash = number.lastIndexOf('-');
            try {
                max = Math.max(max, Integer.parseInt(number.substring(dash + 1)));
            } catch (NumberFormatException | IndexOutOfBoundsException failure) {
                throw new IOException("Invalid invoice number in MySQL: " + number, failure);
            }
        }
        return max;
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
