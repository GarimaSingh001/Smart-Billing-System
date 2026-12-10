package service;

import exception.InvalidInputException;
import java.util.ArrayList;
import java.util.List;
import model.Customer;

/** Adds, finds and links customers. The cashier can also choose Walk-in. */
public class CustomerService {
    /** Id used by bills that are not linked to a registered customer. */
    public static final String WALK_IN_ID = "WALK-IN";

    /** The anonymous customer used when nobody is registered. */
    public static final Customer WALK_IN = new Customer(WALK_IN_ID, "Walk-in", "-");

    private final List<Customer> customers;

    /** Creates the service around a list loaded from the repository. */
    public CustomerService(List<Customer> customers) {
        this.customers = new ArrayList<>(customers);
    }

    /** Adds a customer with a generated id; rejects blank names, bad phones and duplicates. */
    public Customer addCustomer(String name, String phone) throws InvalidInputException {
        Customer customer = prepareCustomer(name, phone);
        customers.add(customer);
        return customer;
    }

    /** Validates details and creates an ID without adding the customer to the session collection. */
    public Customer prepareCustomer(String name, String phone) throws InvalidInputException {
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Customer name cannot be blank.");
        }
        if (phone == null || !phone.trim().matches("\\d{10}")) {
            throw new InvalidInputException("Phone must be exactly 10 digits.");
        }
        if (findByPhone(phone) != null) {
            throw new InvalidInputException("A customer with phone " + phone.trim() + " already exists.");
        }
        return new Customer(nextId(), name, phone);
    }

    /** Finds a customer by phone number, or returns null when no customer matches. */
    public Customer findByPhone(String phone) {
        String wanted = phone == null ? "" : phone.trim();
        for (Customer customer : customers) {
            if (customer.getPhone().equals(wanted)) { return customer; }
        }
        return null;
    }

    /** Keeps a JDBC-loaded customer in this session's collection so bill links are saved later. */
    public Customer remember(Customer customer) {
        if (customer == null) throw new IllegalArgumentException("Customer is required.");
        Customer existing = findById(customer.getCustomerId());
        if (existing != null) return existing;
        customers.add(customer);
        return customer;
    }

    /** Replaces a session customer after a successful database update. */
    public void replaceCustomer(Customer updated) throws InvalidInputException {
        if (updated == null) throw new InvalidInputException("Customer is required.");
        Customer phoneMatch = findByPhone(updated.getPhone());
        if (phoneMatch != null && !phoneMatch.getCustomerId().equals(updated.getCustomerId())) {
            throw new InvalidInputException("A customer with phone " + updated.getPhone() + " already exists.");
        }
        for (int index = 0; index < customers.size(); index++) {
            if (customers.get(index).getCustomerId().equals(updated.getCustomerId())) {
                customers.set(index, updated);
                return;
            }
        }
        customers.add(updated);
    }

    /** Finds a customer by id or returns null; WALK-IN is always found. */
    public Customer findById(String customerId) {
        if (WALK_IN.getCustomerId().equals(customerId)) {
            return WALK_IN;
        }
        for (Customer customer : customers) {
            if (customer.getCustomerId().equals(customerId)) { return customer; }
        }
        return null;
    }

    /** Links a bill to a customer; walk-in bills are not stored. */
    public void linkBill(String customerId, String billId) throws InvalidInputException {
        if (WALK_IN.getCustomerId().equals(customerId)) {
            return;
        }
        Customer customer = findById(customerId);
        if (customer == null) { throw new InvalidInputException("Unknown customer id: " + customerId); }
        customer.addBillId(billId);
    }

    /** Returns a copy of all registered customers (for saving). */
    public List<Customer> getAllCustomers() {
        return new ArrayList<>(customers);
    }

    /** Compatibility alias for callers using the shorter method name. */
    public List<Customer> getAll() {
        return getAllCustomers();
    }

    private String nextId() {
        int max = 0;
        for (Customer c : customers) {
            try {
                max = Math.max(max, Integer.parseInt(c.getCustomerId().substring(1)));
            } catch (NumberFormatException | StringIndexOutOfBoundsException e) {
                // ids that do not follow C001 are skipped
            }
        }
        return String.format("C%03d", max + 1);
    }
}
