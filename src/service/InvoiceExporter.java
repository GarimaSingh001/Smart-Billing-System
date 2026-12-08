package service;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import model.Bill;
import ui.InvoicePrinter;

/** Exports a saved invoice as UTF-8 text without overwriting previous exports. */
public final class InvoiceExporter {
    private final Path directory;

    public InvoiceExporter(Path directory) {
        this.directory = Objects.requireNonNull(directory).toAbsolutePath().normalize();
    }

    public Path export(Bill bill) throws IOException {
        Objects.requireNonNull(bill, "Missing invoice");
        String number = bill.getInvoiceNo();
        if (!number.matches("SM-[0-9]+")) {
            throw new IllegalArgumentException("Unsupported invoice number for export.");
        }
        Files.createDirectories(directory);
        Path target = directory.resolve(number + ".txt");
        try (BufferedWriter writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            writer.write(InvoicePrinter.format(bill));
        }
        return target;
    }
}
