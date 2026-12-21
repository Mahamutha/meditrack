package com.airtribe.meditrack.service;

import com.airtribe.meditrack.constants.Constants;

import java.time.LocalDateTime;
import java.util.TimerTask;

/**
 * Runs on a java.util.Timer thread and sends reminders for appointments that start soon.
 * The checking logic is in AppointmentService.sendReminders, which takes the time as a
 * parameter, so it can be tested without waiting for a timer.
 */
public class ReminderTask extends TimerTask {

    private final AppointmentService appointmentService;

    public ReminderTask(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @Override
    public void run() {
        try {
            appointmentService.sendReminders(LocalDateTime.now(), Constants.REMINDER_WINDOW_MINUTES);
        } catch (RuntimeException e) {
            // An exception that escapes run() stops the Timer thread for good, so it is reported and the next run goes on.
            System.err.println("Reminder check failed: " + e.getMessage());
        }
    }
}
