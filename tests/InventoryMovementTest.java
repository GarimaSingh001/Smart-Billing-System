import exception.InvalidInputException;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import model.Cart;
import model.Category;
import model.InventoryMovement;
import model.Product;
import payment.CashPayment;
import payment.FixedDiscount;
import repository.BillRepository;
import service.BillingService;
import service.InventoryService;
import util.Inventory;

/** Checks restock/sale movement recording and rollback behavior. */
public final class InventoryMovementTest {
    private InventoryMovementTest() { }

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("movement-test-");
        try {
            Inventory inventory = new Inventory();
            Product product = new Product("MOVE-1", "Rice", Category.GROCERY,
                    new BigDecimal("10.00"), 5, 1);
            inventory.addProduct(product);
            InventoryService service = new InventoryService(inventory);
            service.receiveStock("MOVE-1", 3);
            InventoryMovement restock = only(inventory.getPendingMovements(), 0);
            check(restock.getMovementType().equals("RESTOCK") && restock.getQuantityChange() == 3,
                    "restock records type and positive delta");
            check(restock.getQuantityAfter() == 8 && restock.getReferenceId() == null,
                    "restock records resulting balance without a reference");

            Cart cart = new Cart();
            cart.addItem(product, 2);
            BillingService billing = new BillingService(inventory, 0,
                    new BillRepository(directory.resolve("bills.xml").toString()));
            billing.checkout(cart, "cashier", "WALK-IN", new FixedDiscount(BigDecimal.ZERO),
                    new CashPayment(new BigDecimal("100")));
            InventoryMovement sale = only(inventory.getPendingMovements(), 1);
            check(sale.getMovementType().equals("SALE") && sale.getQuantityChange() == -2,
                    "successful sale records negative delta");
            check(sale.getQuantityAfter() == 6 && sale.getReferenceId().equals("SM-0001"),
                    "sale records balance and invoice reference");

            Path blockedParent = directory.resolve("not-a-directory");
            Files.writeString(blockedParent, "file");
            Cart failedCart = new Cart();
            failedCart.addItem(product, 1);
            InventoryMovement beforeFailure = inventory.getPendingMovements().get(1);
            BillingService failingBilling = new BillingService(inventory, 1,
                    new BillRepository(blockedParent.resolve("bills.xml").toString()));
            try {
                failingBilling.checkout(failedCart, "cashier", "WALK-IN", new FixedDiscount(BigDecimal.ZERO),
                        new CashPayment(new BigDecimal("100")));
                throw new AssertionError("Failed invoice persistence succeeded");
            } catch (InvalidInputException expected) { }
            check(product.getQuantity() == 6, "failed invoice persistence restores stock");
            check(inventory.getPendingMovements().size() == 2
                    && inventory.getPendingMovements().get(1) == beforeFailure,
                    "failed checkout does not record a sale movement");
            System.out.println("PASS: InventoryMovementTest (6 checks)");
        } finally {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static InventoryMovement only(List<InventoryMovement> movements, int index) {
        return movements.get(index);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
