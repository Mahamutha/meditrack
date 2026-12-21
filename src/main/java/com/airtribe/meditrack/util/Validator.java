package com.airtribe.meditrack.util;


import com.airtribe.meditrack.exception.InvalidDataException;


import java.util.regex.Pattern;


/**
 * All input rules live here, so every entity validates the same way.
 * Commas are rejected in text because CSV uses them as separators.
 */
public final class Validator {


    private static final Pattern PHONE = Pattern.compile("\\+?\\d{7,15}");


    private Validator() {
    }


    public static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new InvalidDataException(field + " must not be blank");
        }
        if (value.contains(",") || value.contains(";")) {
            throw new InvalidDataException(field + " must not contain ',' or ';'");
        }
        return value.trim();
    }


    /** For free text such as symptoms, where commas are normal. */
    public static String requireNotBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new InvalidDataException(field + " must not be blank");
        }
        return value.trim();
    }


    public static int requireAge(int age) {
        if (age < 0 || age > 150) {
            throw new InvalidDataException("age must be between 0 and 150");
        }
        return age;
    }


    public static String requirePhone(String phone) {
        if (phone == null || !PHONE.matcher(phone.trim()).matches()) {
            throw new InvalidDataException("phone must be 7 to 15 digits, optionally starting with '+'");
        }
        return phone.trim();
    }


    public static double requireNonNegative(double value, String field) {
        if (!Double.isFinite(value) || value < 0) {
            throw new InvalidDataException(field + " must be a finite number, zero or more");
        }
        return value;
    }


    public static <T> T requireNonNull(T value, String field) {
        if (value == null) {
            throw new InvalidDataException(field + " is required");
        }
        return value;
    }
}
