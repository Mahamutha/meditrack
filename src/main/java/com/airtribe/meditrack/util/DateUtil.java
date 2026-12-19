package com.airtribe.meditrack.util;

import com.airtribe.meditrack.exception.InvalidDataException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** Parses and formats appointment date-times in the form yyyy-MM-dd HH:mm. */
public final class DateUtil {

    public static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private DateUtil() {
    }

    public static LocalDateTime parse(String text) {
        try {
            return LocalDateTime.parse(text.trim(), FORMAT);
        } catch (DateTimeParseException | NullPointerException e) {
            // Chain the original parse error so the cause is not lost.
            throw new InvalidDataException("date must look like yyyy-MM-dd HH:mm", e);
        }
    }

    /** True if two appointments that each last {@code minutes} would overlap. Back-to-back is not an overlap. */
    public static boolean overlaps(LocalDateTime a, LocalDateTime b, int minutes) {
        return Duration.between(a, b).abs().compareTo(Duration.ofMinutes(minutes)) < 0;
    }

    public static String format(LocalDateTime dateTime) {
        return dateTime.format(FORMAT);
    }
}
