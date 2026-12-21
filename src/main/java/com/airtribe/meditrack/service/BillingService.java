package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DataStore;

import java.util.List;

public class BillingService {

    private final DataStore<Bill> bills;
    private final AppointmentService appointmentService;

    public BillingService(DataStore<Bill> bills, AppointmentService appointmentService) {
        this.bills = bills;
        this.appointmentService = appointmentService;
    }

    /** 
    * Creates one bill per appointment. Only a COMPLETED appointment can be billed.
    * COMPLETED is a final state, so a billed appointment can never be cancelled afterwards.
    */
    public Bill generateBill(int appointmentId) {
        Appointment appointment = appointmentService.getOrThrow(appointmentId);
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new InvalidDataException("cannot bill appointment #" + appointmentId + ": it is "
                                           + appointment.getStatus() + " (only completed appointments can be billed)");
        }
        if (bills.findAll(b -> b.getAppointmentId() == appointmentId).size() > 0) {
            throw new InvalidDataException("appointment #" + appointmentId + " already has a bill");
        }
        Bill bill = BillFactory.forAppointment(appointment.getPatient(), appointment);
        bills.save(bill);
        return bill;
    }

    public List<Bill> listAll() {
        return bills.findAll();
    }

    /** Stream: total revenue across all bills, including tax. */
    public double totalRevenue() {
        return bills.findAll().stream().mapToDouble(Bill::totalAmount).sum();
    }
}
