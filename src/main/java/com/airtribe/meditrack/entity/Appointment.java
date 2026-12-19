package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.contract.Identifiable;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.Validator;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Comparator;

/**
 * A booking between a patient and a doctor. Implements Cloneable with a deep copy of the patient.
 * The doctor is shared, not copied: doctors are shared resources, and a copy of a doctor
 * would show stale data.
 *
 * <p>Natural order (Comparable) is by date and time, then by id. Equality is by id only, which is
 * consistent with that order, because two appointments with the same id are the same booking.
 */
public class Appointment implements Identifiable, Cloneable, Serializable, Comparable<Appointment> {

    private static final long serialVersionUID = 1L;

    private static final Comparator<Appointment> NATURAL_ORDER =
            Comparator.comparing(Appointment::getDateTime).thenComparingInt(Appointment::getId);

    private final int id;
    private Patient patient;
    private final Doctor doctor;
    private final LocalDateTime dateTime;
    private AppointmentStatus status;

    public Appointment(int id, Patient patient, Doctor doctor, LocalDateTime dateTime) {
        this.id = id;
        this.patient = Validator.requireNonNull(patient, "patient");
        this.doctor = Validator.requireNonNull(doctor, "doctor");
        this.dateTime = Validator.requireNonNull(dateTime, "dateTime");
        this.status = AppointmentStatus.PENDING;
    }

    @Override
    public int getId() {
        return id;
    }

    public Patient getPatient() {
        return patient;
    }

    public Doctor getDoctor() {
        return doctor;
    }

    public LocalDateTime getDateTime() {
        return dateTime;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public void confirm() {
        moveTo(AppointmentStatus.CONFIRMED);
    }

    public void cancel() {
        moveTo(AppointmentStatus.CANCELLED);
    }

    public void complete() {
        moveTo(AppointmentStatus.COMPLETED);
    }

    private void moveTo(AppointmentStatus next) {
        if (!status.canMoveTo(next)) {
            throw new InvalidDataException("cannot change appointment #" + id + " from " + status + " to " + next);
        }
        status = next;
    }

    /** Deep copy of the patient, shared doctor, same id and time. */
    @Override
    public Appointment clone() {
        try {
            Appointment copy = (Appointment) super.clone();
            copy.patient = this.patient.clone();
            return copy;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError("Appointment implements Cloneable", e);
        }
    }

    @Override
    public int compareTo(Appointment other) {
        return NATURAL_ORDER.compare(this, other);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass()) {
            return false;
        }
        return id == ((Appointment) other).id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public String toString() {
        return "Appointment #" + id + " " + patient.getName() + " with " + doctor.getName()
                + " at " + dateTime + " [" + status + "]";
    }
}
