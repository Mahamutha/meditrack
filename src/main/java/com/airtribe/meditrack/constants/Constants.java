package com.airtribe.meditrack.constants;

import java.time.DayOfWeek;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Application-wide configuration.
 *
 * <p>The static block runs once, when the class is first initialized. It is used here to
 * compute values that are not simple literals.
 */
public final class Constants {

    public static final double TAX_RATE;
    public static final int SENIOR_AGE;
    public static final double SENIOR_DISCOUNT;
    public static final double INSURANCE_COVERAGE;
    public static final String DATA_DIR;
    public static final String DOCTORS_FILE;
    public static final String PATIENTS_FILE;
    public static final String APPOINTMENTS_FILE;
    public static final String SNAPSHOT_FILE;
    public static final int REMINDER_WINDOW_MINUTES;
    public static final int REMINDER_CHECK_SECONDS;
    public static final int CLINIC_START_HOUR;
    public static final int CLINIC_END_HOUR;
    public static final int SLOT_MINUTES;
    public static final int SLOT_SEARCH_DAYS;
    public static final int MAX_SLOT_SUGGESTIONS;
    public static final Set<DayOfWeek> WORKING_DAYS;

    static {
        TAX_RATE = 0.18;
        SENIOR_AGE = 60;
        SENIOR_DISCOUNT = 0.10;
        INSURANCE_COVERAGE = 0.80;
        DATA_DIR = "data";
        DOCTORS_FILE = "doctors.csv";
        PATIENTS_FILE = "patients.csv";
        APPOINTMENTS_FILE = "appointments.csv";
        SNAPSHOT_FILE = "snapshot.ser";
        REMINDER_WINDOW_MINUTES = 60;
        REMINDER_CHECK_SECONDS = 60;
        CLINIC_START_HOUR = 9;
        CLINIC_END_HOUR = 17;
        SLOT_MINUTES = 30;
        SLOT_SEARCH_DAYS = 14;
        MAX_SLOT_SUGGESTIONS = 10;
        WORKING_DAYS = Collections.unmodifiableSet(
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY));
    }

    private Constants() {
        // Utility class: no instances.
    }
}
