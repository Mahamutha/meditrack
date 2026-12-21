package com.airtribe.meditrack.util;


import com.airtribe.meditrack.exception.InvalidDataException;


import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;


/** Parses and formats appointment date-times in the form yyyy-MM-dd HH:mm. */
public final class DateUtil {


    // STRICT rejects impossible dates such as 2026-02-30. The default (SMART) would quietly turn it into Feb 28.
    // STRICT needs "uuuu" (year), not "yyyy" (year of era).
    public static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT);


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
