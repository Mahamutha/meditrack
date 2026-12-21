package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Appointment;

/**
 * Observer pattern: the observer side. AppointmentService (the subject) calls every registered
 * listener when something happens, without knowing what the listeners do.
 */
@FunctionalInterface
public interface AppointmentListener {

    void onEvent(AppointmentEvent event, Appointment appointment);
}
