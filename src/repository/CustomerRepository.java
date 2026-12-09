package repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import model.Customer;

/** Stores customers and linked invoice IDs in XML. */
public class CustomerRepository extends PropertiesFileRepository<Customer> {
    public CustomerRepository() { this("data/customers.xml"); }
    public CustomerRepository(String path) { super(path); }

    @Override
    protected Customer readRecord(Properties fields, String key) {
        int count = Integer.parseInt(required(fields, key + "invoiceCount"));
        if (count < 0 || count > fields.size()) {
            throw new IllegalArgumentException("Invalid customer invoice count");
        }
        List<String> ids = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            ids.add(required(fields, key + "invoice." + index));
        }
        return new Customer(required(fields, key + "id"), required(fields, key + "name"),
                required(fields, key + "phone"), ids);
    }

    @Override
    protected void writeRecord(Properties fields, String key, Customer customer) {
        fields.setProperty(key + "id", customer.getCustomerId());
        fields.setProperty(key + "name", customer.getName());
        fields.setProperty(key + "phone", customer.getPhone());
        List<String> ids = customer.getBillIds();
        fields.setProperty(key + "invoiceCount", Integer.toString(ids.size()));
        for (int index = 0; index < ids.size(); index++) {
            fields.setProperty(key + "invoice." + index, ids.get(index));
        }
    }
}
