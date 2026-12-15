import exception.InvalidInputException;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import model.Category;
import model.PerishableProduct;
import model.Product;
import service.ProductCsvService;
import service.ProductService;
import util.Inventory;

/** Checks CSV round trips, validation, BOM handling, and safe export behavior. */
public final class ProductCsvServiceTest {
    private ProductCsvServiceTest() { }

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("product-csv-test-");
        try {
            Inventory source = new Inventory();
            ProductService sourceService = new ProductService(source);
            sourceService.addProduct(new Product("CSV-2", "Rice", Category.GROCERY,
                    new BigDecimal("80"), 20, 3));
            sourceService.addProduct(new PerishableProduct("CSV-1", "Milk", Category.DAIRY,
                    new BigDecimal("35.50"), 12, 2, LocalDate.of(2027, 6, 30)));
            ProductCsvService exporter = new ProductCsvService(sourceService);
            Path export = directory.resolve("products.csv");
            exporter.exportTo(export);
            String csv = Files.readString(export);
            check(csv.lines().count() == 3, "export writes header and both products");
            check(csv.indexOf("CSV-1") < csv.indexOf("CSV-2"), "export order is deterministic by ID");
            check(csv.contains("CSV-2,Rice,GROCERY,80.00,20,3,"), "regular product exports an empty expiry column");
            check(csv.contains("CSV-1,Milk,DAIRY,35.50,12,2,2027-06-30"), "perishable expiry is exported");
            try { exporter.exportTo(export); throw new AssertionError("Existing file was overwritten"); }
            catch (FileAlreadyExistsException expected) { }

            Inventory destination = new Inventory();
            ProductService destinationService = new ProductService(destination);
            ProductCsvService importer = new ProductCsvService(destinationService);
            check(importer.importFrom(export) == 2, "import adds both products");
            check(destinationService.searchById("CSV-1") instanceof PerishableProduct,
                    "import reconstructs perishable subtype");
            check(destinationService.searchById("CSV-2").getQuantity() == 20,
                    "import reconstructs regular product fields");

            Path bomFile = directory.resolve("bom.csv");
            Files.writeString(bomFile, "\uFEFFproduct_id,name,category,price,quantity,reorder_level,expiry_date\n"
                    + "BOM-1,Tea,GROCERY,10.00,5,1,\n");
            check(importer.importFrom(bomFile) == 1, "import accepts UTF-8 BOM header");

            Path invalidFile = directory.resolve("invalid.csv");
            Files.writeString(invalidFile, "NEW-1,Valid,GROCERY,10.00,5,1\n"
                    + "BAD-1,Invalid,GROCERY,wrong,5,1\n");
            try { importer.importFrom(invalidFile); throw new AssertionError("Invalid row accepted"); }
            catch (IOException expected) { }
            check(!destination.exists("NEW-1"), "invalid file does not partially import earlier valid rows");
            System.out.println("PASS: ProductCsvServiceTest (10 checks)");
        } finally {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
