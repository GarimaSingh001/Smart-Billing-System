package repository;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** Stores an ordered set of typed records in a Java Properties XML document. */
public abstract class PropertiesFileRepository<T> implements Repository<T> {
    private final Path file;
    private final List<String> warnings = new ArrayList<>();

    protected PropertiesFileRepository(String path) {
        file = Path.of(path);
    }

    protected abstract T readRecord(Properties fields, String key);
    protected abstract void writeRecord(Properties fields, String key, T item);

    public Path getFile() { return file; }
    public List<String> getWarnings() { return List.copyOf(warnings); }

    protected static String required(Properties fields, String key) {
        String value = fields.getProperty(key);
        if (value == null) {
            throw new IllegalArgumentException("Missing field " + key);
        }
        return value;
    }

    @Override
    public List<T> loadAll() throws IOException {
        warnings.clear();
        if (Files.notExists(file)) {
            saveAll(List.of());
            return new ArrayList<>();
        }
        Properties fields = new Properties();
        try (InputStream input = Files.newInputStream(file)) {
            fields.loadFromXML(input);
        }
        int count;
        try {
            count = Integer.parseInt(required(fields, "count"));
            if (count < 0 || count > fields.size() - 1) {
                throw new IllegalArgumentException("Invalid record count");
            }
        } catch (IllegalArgumentException failure) {
            throw new IOException("Invalid record count in " + file.getFileName(), failure);
        }
        List<T> result = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            try {
                result.add(readRecord(fields, index + "."));
            } catch (RuntimeException failure) {
                warnings.add("Skipped record " + (index + 1) + " in " + file.getFileName()
                        + " (" + failure.getMessage() + ")");
            }
        }
        return result;
    }

    @Override
    public void saveAll(List<T> items) throws IOException {
        Properties fields = new Properties();
        fields.setProperty("count", Integer.toString(items.size()));
        for (int index = 0; index < items.size(); index++) {
            writeRecord(fields, index + ".", items.get(index));
        }
        Path parent = file.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "supermart-", ".tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temporary)) {
                fields.storeToXML(output, "SuperMart records", "UTF-8");
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
