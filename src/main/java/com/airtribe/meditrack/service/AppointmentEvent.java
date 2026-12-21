package com.airtribe.meditrack.service;

/** What happened to an appointment. Sent to every AppointmentListener. */
public enum AppointmentEvent {
    BOOKED,
    CONFIRMED,
    CANCELLED,
    COMPLETED,
    REMINDER
}
