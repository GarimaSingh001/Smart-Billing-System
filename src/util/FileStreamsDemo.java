package util;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Demonstrates byte streams and character streams with safe resource handling. */
public final class FileStreamsDemo {
    private FileStreamsDemo() { }

    public static void run(Path directory) throws IOException {
        Files.createDirectories(directory);
        copyBytes(directory.resolve("sample.bin"), directory.resolve("sample-copy.bin"));
        writeAndReadText(directory.resolve("products-sample.csv"));
    }

    private static void copyBytes(Path source, Path destination) throws IOException {
        byte[] sample = {0, 1, 2, 10, 13, 127, (byte) 128, (byte) 255};
        try (FileOutputStream output = new FileOutputStream(source.toFile())) {
            output.write(sample);
        }

        int copied = 0;
        byte[] buffer = new byte[4];
        try (FileInputStream input = new FileInputStream(source.toFile());
             FileOutputStream output = new FileOutputStream(destination.toFile())) {
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
                copied += count;
            }
        }
        System.out.println("Byte stream copied " + copied + " bytes to " + destination.toAbsolutePath());
    }

    private static void writeAndReadText(Path file) throws IOException {
        try (FileWriter writer = new FileWriter(file.toFile(), StandardCharsets.UTF_8)) {
            writer.write("product_id,name,category,price,quantity,reorder_level,expiry_date\n");
            writer.write("DEMO901,Demo Yogurt,DAIRY,35.50,12,3,2027-06-30\n");
            writer.write("DEMO902,Demo Rice,GROCERY,80.00,25,5,\n");
        }

        System.out.println("Character stream read from " + file.toAbsolutePath() + ":");
        try (FileReader reader = new FileReader(file.toFile(), StandardCharsets.UTF_8)) {
            char[] buffer = new char[128];
            int count;
            while ((count = reader.read(buffer)) != -1) {
                System.out.print(new String(buffer, 0, count));
            }
        }
    }
}
