package com.airtribe.meditrack.entity;

/** Appointment lifecycle. The enum itself knows which moves are allowed. */
public enum AppointmentStatus {
    PENDING,
    CONFIRMED,
    CANCELLED,
    COMPLETED;

    public boolean canMoveTo(AppointmentStatus next) {
        switch (this) {
            case PENDING:
                return next == CONFIRMED || next == CANCELLED;
            case CONFIRMED:
                return next == COMPLETED || next == CANCELLED;
            default:
                // CANCELLED and COMPLETED are final states.
                return false;
        }
    }
}
