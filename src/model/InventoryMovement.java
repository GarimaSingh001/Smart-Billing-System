package model;

import java.time.LocalDateTime;
import java.util.Objects;

/** Immutable audit record for a stock change. Positive deltas add stock; negative deltas sell stock. */
public final class InventoryMovement {
    private final String productId;
    private final String movementType;
    private final int quantityChange;
    private final int quantityAfter;
    private final String referenceId;
    private final LocalDateTime occurredAt;

    public InventoryMovement(String productId, String movementType, int quantityChange,
                             int quantityAfter, String referenceId, LocalDateTime occurredAt) {
        if (productId == null || productId.isBlank() || movementType == null || movementType.isBlank()) {
            throw new IllegalArgumentException("Movement product and type are required.");
        }
        if (quantityChange == 0 || quantityAfter < 0) {
            throw new IllegalArgumentException("Movement quantity is invalid.");
        }
        this.productId = productId.trim();
        this.movementType = movementType.trim();
        this.quantityChange = quantityChange;
        this.quantityAfter = quantityAfter;
        this.referenceId = referenceId;
        this.occurredAt = Objects.requireNonNull(occurredAt, "Movement time is required.");
    }

    public String getProductId() { return productId; }
    public String getMovementType() { return movementType; }
    public int getQuantityChange() { return quantityChange; }
    public int getQuantityAfter() { return quantityAfter; }
    public String getReferenceId() { return referenceId; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
}
