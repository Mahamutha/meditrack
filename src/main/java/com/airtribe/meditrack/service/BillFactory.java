package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.entity.BillType;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.util.IdGenerator;

/**
 * Factory: the one place that creates Bill objects. Callers name a BillType,
 * and the factory assigns the id and fills in the details.
 */
public final class BillFactory {

    private BillFactory() {
    }

    /** Uses the billing type the patient qualifies for (overridden in Patient). */
    public static Bill forAppointment(Patient patient, Appointment appointment) {
        return create(patient.billType(), patient, appointment);
    }

    public static Bill create(BillType type, Patient patient, Appointment appointment) {
        return new Bill(IdGenerator.getInstance().nextId("bill"), patient.getId(), patient.getName(),
                appointment.getId(), type, appointment.getDoctor().getConsultationFee());
    }
}
