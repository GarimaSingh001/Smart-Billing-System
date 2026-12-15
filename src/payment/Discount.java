package payment;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Each rule returns the amount to subtract from a subtotal. */
@FunctionalInterface
public interface Discount {
    BigDecimal apply(BigDecimal amount);

    static Discount fixed(BigDecimal value) {
        if (value == null || value.signum() < 0) {
            throw new IllegalArgumentException("Fixed discount must be non-negative.");
        }
        BigDecimal limit = value.setScale(2, RoundingMode.HALF_UP);
        return amount -> limit.min(subtotal(amount));
    }

    /** A rate of 10 means ten percent. */
    static Discount percentage(BigDecimal rate) {
        if (rate == null || rate.signum() < 0 || rate.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Discount percentage must be between 0 and 100.");
        }
        return amount -> subtotal(amount).multiply(rate).movePointLeft(2)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal subtotal(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException("Subtotal must be non-negative.");
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
