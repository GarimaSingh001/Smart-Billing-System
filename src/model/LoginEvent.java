package model;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/** Immutable record of a security-related event in the application. */
public final class LoginEvent implements Comparable<LoginEvent> {

    private final String eventId;
    private final String username;
    private final String eventType;
    private final String description;
    private final LocalDateTime occurredAt;

    /** Creates a new event and assigns it a unique identifier and current timestamp. */
    public LoginEvent(String username, String eventType, String description) {
        this(UUID.randomUUID().toString(), username, eventType, description, LocalDateTime.now());
    }

    /** Recreates an event using values read from persistent storage. */
    public LoginEvent(String eventId, String username, String eventType,
                      String description, LocalDateTime occurredAt) {
        this.eventId = requireText(eventId, "Event id");
        this.username = requireText(username, "Username");
        this.eventType = requireText(eventType, "Event type");
        this.description = requireText(description, "Description");
        this.occurredAt = Objects.requireNonNull(occurredAt, "Event timestamp is required.");
    }

    /** Returns the unique event identifier. */
    public String getEventId() { return eventId; }

    /** Returns the username associated with the event. */
    public String getUsername() { return username; }

    /** Returns the event category, such as LOGIN_SUCCESS or ACCOUNT_LOCKED. */
    public String getEventType() { return eventType; }

    /** Returns the human-readable event description. */
    public String getDescription() { return description; }

    /** Returns the local date and time when the event occurred. */
    public LocalDateTime getOccurredAt() { return occurredAt; }

    /** Orders events from oldest to newest, with the identifier as a stable tie-breaker. */
    @Override
    public int compareTo(LoginEvent other) {
        int byTime = occurredAt.compareTo(other.occurredAt);
        return byTime != 0 ? byTime : eventId.compareTo(other.eventId);
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " must not be blank.");
        }
        return value.trim();
    }
}
