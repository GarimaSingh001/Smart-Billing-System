package repository;

import java.util.Properties;
import model.Role;
import model.User;

/** Stores login accounts and password hashes in XML. */
public class UserRepository extends PropertiesFileRepository<User> {
    public UserRepository() { this("data/users.xml"); }
    public UserRepository(String path) { super(path); }

    @Override
    protected User readRecord(Properties fields, String key) {
        return User.create(required(fields, key + "id"), required(fields, key + "name"),
                required(fields, key + "hash"), Role.valueOf(required(fields, key + "role")));
    }

    @Override
    protected void writeRecord(Properties fields, String key, User user) {
        fields.setProperty(key + "id", user.getUserId());
        fields.setProperty(key + "name", user.getUsername());
        fields.setProperty(key + "hash", user.getPasswordHash());
        fields.setProperty(key + "role", user.getRole().name());
    }
}
