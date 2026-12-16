import java.time.LocalDateTime;
import model.LoginEvent;

/** Small executable checks for the immutable login-event model. */
public final class LoginEventTest {
    public static void main(String[] args) {
        LocalDateTime firstTime = LocalDateTime.of(2026, 12, 1, 10, 0);
        LocalDateTime secondTime = firstTime.plusMinutes(5);
        LoginEvent first = new LoginEvent("event-1", "cashier", "LOGIN_SUCCESS",
                "Login successful", firstTime);
        LoginEvent second = new LoginEvent("event-2", "admin", "ACCOUNT_LOCKED",
                "Account locked", secondTime);

        check(first.getUsername().equals("cashier"), "username is retained");
        check(first.getEventType().equals("LOGIN_SUCCESS"), "event type is retained");
        check(first.getOccurredAt().equals(firstTime), "timestamp is retained");
        check(first.compareTo(second) < 0, "events sort chronologically");
        expectInvalid(() -> new LoginEvent(" ", "cashier", "LOGIN_SUCCESS", "ok", firstTime));
        expectInvalid(() -> new LoginEvent("id", "cashier", " ", "ok", firstTime));
        System.out.println("LoginEventTest passed (6 checks).");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void expectInvalid(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // Expected validation result.
        }
    }
}
