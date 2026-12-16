package repository;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import model.LoginEvent;

/** Stores and retrieves login and account-security events in MySQL. */
public final class JdbcLoginHistoryRepository {

    private final String url;
    private final String username;
    private final String password;

    /** Creates the repository using the same MySQL connection settings as the catalog. */
    public JdbcLoginHistoryRepository(String url, String username, String password) {
        if (url == null || url.isBlank() || username == null || password == null) {
            throw new IllegalArgumentException("MySQL connection settings are required.");
        }
        this.url = url;
        this.username = username;
        this.password = password;
    }

    /** Inserts one security event using bound SQL parameters. */
    public void save(LoginEvent event) throws IOException {
        if (event == null) throw new IllegalArgumentException("Login event is required.");
        String sql = "INSERT INTO login_history "
                + "(event_id, username, event_type, description, occurred_at) VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = connect();
             PreparedStatement insert = connection.prepareStatement(sql)) {
            insert.setString(1, event.getEventId());
            insert.setString(2, event.getUsername());
            insert.setString(3, event.getEventType());
            insert.setString(4, event.getDescription());
            insert.setTimestamp(5, Timestamp.valueOf(event.getOccurredAt()));
            insert.executeUpdate();
        } catch (SQLException failure) {
            throw new IOException("Could not save login history: " + failure.getMessage(), failure);
        }
    }

    /** Returns the newest security events first, up to the requested limit. */
    public List<LoginEvent> findRecent(int limit) throws IOException {
        if (limit <= 0) throw new IllegalArgumentException("History limit must be positive.");
        String sql = "SELECT event_id, username, event_type, description, occurred_at "
                + "FROM login_history ORDER BY occurred_at DESC, event_id DESC LIMIT ?";
        List<LoginEvent> events = new ArrayList<>();
        try (Connection connection = connect();
             PreparedStatement select = connection.prepareStatement(sql)) {
            select.setInt(1, limit);
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) events.add(readEvent(rows));
            }
            return events;
        } catch (SQLException | RuntimeException failure) {
            throw new IOException("Could not load login history: " + failure.getMessage(), failure);
        }
    }

    /** Returns the newest events for one username, ignoring case. */
    public List<LoginEvent> findByUsername(String searchUsername, int limit) throws IOException {
        if (searchUsername == null || searchUsername.isBlank()) {
            throw new IllegalArgumentException("Username is required.");
        }
        if (limit <= 0) throw new IllegalArgumentException("History limit must be positive.");
        String sql = "SELECT event_id, username, event_type, description, occurred_at "
                + "FROM login_history WHERE LOWER(username) = LOWER(?) "
                + "ORDER BY occurred_at DESC, event_id DESC LIMIT ?";
        List<LoginEvent> events = new ArrayList<>();
        try (Connection connection = connect();
             PreparedStatement select = connection.prepareStatement(sql)) {
            select.setString(1, searchUsername.trim());
            select.setInt(2, limit);
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) events.add(readEvent(rows));
            }
            return events;
        } catch (SQLException | RuntimeException failure) {
            throw new IOException("Could not search login history: " + failure.getMessage(), failure);
        }
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    private static LoginEvent readEvent(ResultSet row) throws SQLException {
        Timestamp timestamp = row.getTimestamp("occurred_at");
        return new LoginEvent(row.getString("event_id"), row.getString("username"),
                row.getString("event_type"), row.getString("description"), timestamp.toLocalDateTime());
    }
}
