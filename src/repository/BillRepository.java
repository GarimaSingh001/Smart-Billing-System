package repository;

import java.io.IOException;
import java.util.List;
import java.util.Properties;
import model.Bill;

/** File-backed invoice repository used by isolated tests. */
public class BillRepository extends PropertiesFileRepository<Bill> {
    /** Uses the default file data/bills.xml. */
    public BillRepository() {
        this("data/bills.xml");
    }

    /** Uses a custom file path (handy for tests). */
    public BillRepository(String path) {
        super(path);
    }

    /** Parses a bill line (needs Bill.fromCsv from Member C). */
    @Override
    protected Bill readRecord(Properties fields, String key) {
        return Bill.fromCsv(required(fields, key + "snapshot"));
    }

    /** Formats a bill line. */
    @Override
    protected void writeRecord(Properties fields, String key, Bill item) {
        fields.setProperty(key + "snapshot", item.toCsv());
    }

    /** Saves one finished bill straight away by appending it to the file. */
    public void appendBill(Bill bill) throws IOException {
        saveNewBill(bill);
    }

    /** Validates file history and replaces it with the new invoice included. */
    public void saveNewBill(Bill bill) throws IOException {
        List<Bill> saved = loadAll();
        if (!getWarnings().isEmpty()) {
            throw new IOException("Invoice history contains malformed rows; repair it before checkout.");
        }
        for (Bill previous : saved) {
            if (previous.getInvoiceNo().equals(bill.getInvoiceNo())) {
                throw new IOException("Invoice number already exists; reload invoice history.");
            }
        }
        saved.add(bill);
        saveAll(saved);
    }

    /** Returns the highest invoice number saved so far (0 if none), e.g. SM-0007 gives 7. */
    public int getLastInvoiceNumber() throws IOException {
        int max = 0;
        List<Bill> bills = loadAll();
        for (Bill bill : bills) {
            String no = bill.getInvoiceNo();
            int dash = no.lastIndexOf('-');
            try {
                max = Math.max(max, Integer.parseInt(no.substring(dash + 1)));
            } catch (NumberFormatException e) {
                // an odd invoice number is ignored; the other bills still count
            }
        }
        return max;
    }
}
