package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.util.DateUtil;

import java.io.PrintStream;

/** A listener that prints a one-line notification for each event. */
public class ConsoleNotifier implements AppointmentListener {

    private final PrintStream out;

    public ConsoleNotifier(PrintStream out) {
        this.out = out;
    }

    @Override
    public void onEvent(AppointmentEvent event, Appointment appointment) {
        out.println("[notify] " + event + ": appointment #" + appointment.getId() + " for "
                + appointment.getPatient().getName() + " with Dr. " + appointment.getDoctor().getName()
                + " at " + DateUtil.format(appointment.getDateTime()));
    }
}
