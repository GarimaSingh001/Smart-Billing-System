package payment;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Cash or simulated UPI payment for a single checkout. */
public final class Payment {
    private final BigDecimal tendered;
    private final String upiId;
    private BigDecimal change = new BigDecimal("0.00");

    private Payment(BigDecimal tendered, String upiId) {
        this.tendered = tendered;
        this.upiId = upiId;
    }

    public static Payment cash(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException("Cash tendered must be non-negative.");
        }
        return new Payment(amount.setScale(2, RoundingMode.HALF_UP), null);
    }

    public static Payment upi(String id) {
        return new Payment(null, id == null ? "" : id.trim());
    }

    public boolean pay(BigDecimal amount) {
        change = new BigDecimal("0.00");
        if (amount == null || amount.signum() < 0) {
            return false;
        }
        if (upiId != null) {
            return upiId.matches("[^@\\p{javaWhitespace}]+@[^@\\p{javaWhitespace}]+");
        }
        BigDecimal total = amount.setScale(2, RoundingMode.HALF_UP);
        if (tendered.compareTo(total) < 0) {
            return false;
        }
        change = tendered.subtract(total);
        return true;
    }

    public BigDecimal getChange() {
        return change;
    }

    public String getMode() {
        return upiId == null ? "CASH" : "UPI";
    }
}
