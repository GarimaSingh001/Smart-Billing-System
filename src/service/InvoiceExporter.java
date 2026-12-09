package service;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.StreamTokenizer;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import model.Bill;
import ui.InvoicePrinter;

/** Exports a saved invoice as UTF-8 text without overwriting previous exports. */
public final class InvoiceExporter {
    private final Path directory;

    public InvoiceExporter(Path directory) {
        this.directory = Objects.requireNonNull(directory).toAbsolutePath().normalize();
    }

    /** Parses a comma- or whitespace-separated list and keeps each requested invoice once. */
    public static List<String> parseInvoiceNumbers(String input) throws IOException {
        StreamTokenizer tokenizer = new StreamTokenizer(new StringReader(input));
        tokenizer.resetSyntax();
        tokenizer.wordChars('A', 'Z');
        tokenizer.wordChars('a', 'z');
        tokenizer.wordChars('0', '9');
        tokenizer.wordChars('-', '-');
        tokenizer.whitespaceChars(' ', ' ');
        tokenizer.whitespaceChars('\t', '\t');
        tokenizer.whitespaceChars(',', ',');
        Set<String> numbers = new LinkedHashSet<>();
        for (int token = tokenizer.nextToken(); token != StreamTokenizer.TT_EOF; token = tokenizer.nextToken()) {
            if (token != StreamTokenizer.TT_WORD || !tokenizer.sval.matches("(?i)SM-[0-9]+")) {
                throw new IllegalArgumentException("Enter invoice numbers such as SM-0001, SM-0002.");
            }
            numbers.add(tokenizer.sval.toUpperCase(Locale.ROOT));
        }
        if (numbers.isEmpty()) {
            throw new IllegalArgumentException("Enter at least one invoice number.");
        }
        return List.copyOf(numbers);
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
