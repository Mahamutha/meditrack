package com.airtribe.meditrack.util;

import com.airtribe.meditrack.exception.InvalidDataException;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** Reads and writes simple CSV files. Fields never contain commas (see Validator). */
public final class CSVUtil {

    private CSVUtil() {
    }

    /** Joins fields into one CSV line. */
    public static String toLine(String... fields) {
        return String.join(",", fields);
    }

    /** Splits one CSV line. A trailing empty field is kept, so "a,," has 3 fields. */
    public static List<String> fromLine(String line) {
        return Arrays.stream(line.split(",", -1)).collect(Collectors.toList());
    }

    /** Reads all non-blank lines. A missing file returns an empty list, not an error. */
    public static List<String> readLines(Path file) {
        if (!Files.exists(file)) {
            return new ArrayList<>();
        }
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            List<String> lines = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
                    lines.add(line);
                }
            }
            return lines;
        } catch (IOException e) {
            throw new InvalidDataException("could not read " + file, e);
        }
    }

    /** Writes lines to a file, replacing it. Parent folders are created when needed. */
    public static void writeLines(Path file, List<String> lines) {
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                for (String line : lines) {
                    writer.write(line);
                    writer.newLine();
                }
            }
        } catch (IOException e) {
            throw new InvalidDataException("could not write " + file, e);
        }
    }
}
