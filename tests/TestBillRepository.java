import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import model.Bill;
import repository.BillRepository;

/** In-memory invoice repository used by isolated tests without a database. */
final class TestBillRepository implements BillRepository {
    private final List<Bill> bills = new ArrayList<>();
    private final boolean failWrites;

    TestBillRepository() {
        this(false);
    }

    TestBillRepository(boolean failWrites) {
        this.failWrites = failWrites;
    }

    @Override
    public List<Bill> loadAll() {
        return List.copyOf(bills);
    }

    @Override
    public void saveAll(List<Bill> items) throws IOException {
        if (failWrites) {
            throw new IOException("Simulated invoice persistence failure.");
        }
        bills.clear();
        bills.addAll(items);
    }

    @Override
    public void appendBill(Bill bill) throws IOException {
        if (failWrites) {
            throw new IOException("Simulated invoice persistence failure.");
        }
        for (Bill saved : bills) {
            if (saved.getInvoiceNo().equals(bill.getInvoiceNo())) {
                throw new IOException("Duplicate invoice number.");
            }
        }
        bills.add(bill);
    }

    @Override
    public int getLastInvoiceNumber() {
        int max = 0;
        for (Bill bill : bills) {
            String number = bill.getInvoiceNo();
            int dash = number.lastIndexOf('-');
            try {
                max = Math.max(max, Integer.parseInt(number.substring(dash + 1)));
            } catch (NumberFormatException | IndexOutOfBoundsException ignored) {
                // Ignore malformed sequence suffixes in test fixtures.
            }
        }
        return max;
    }
}
