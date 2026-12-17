package repository;

import java.io.IOException;
import model.Bill;

/** Defines persistence operations for invoices. */
public interface BillRepository extends Repository<Bill> {
    /** Saves one completed invoice. */
    void appendBill(Bill bill) throws IOException;

    /** Saves one invoice through the same operation used at checkout. */
    default void saveNewBill(Bill bill) throws IOException {
        appendBill(bill);
    }

    /** Returns the highest saved invoice sequence number. */
    int getLastInvoiceNumber() throws IOException;
}
