package com.airtribe.meditrack.exception;

/** Thrown when an appointment id does not exist. */
public class AppointmentNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AppointmentNotFoundException(int appointmentId) {
        super("Appointment #" + appointmentId + " was not found");
    }
}
