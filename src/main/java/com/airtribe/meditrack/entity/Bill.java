package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.contract.Identifiable;
import com.airtribe.meditrack.contract.Payable;

/**
 * An invoice for one appointment. Immutable: every field is final and there are no setters.
 * Created by BillFactory.
 */
public final class Bill implements Identifiable, Payable {

    private final int id;
    private final int patientId;
    private final String patientName;
    private final int appointmentId;
    private final BillType billType;
    private final double consultationFee;
    private final double discountedBase;

    public Bill(int id, int patientId, String patientName, int appointmentId,
                BillType billType, double consultationFee) {
        this.id = id;
        this.patientId = patientId;
        this.patientName = patientName;
        this.appointmentId = appointmentId;
        this.billType = billType;
        this.consultationFee = consultationFee;
        this.discountedBase = billType.apply(consultationFee);
    }

    @Override
    public int getId() {
        return id;
    }

    public int getPatientId() {
        return patientId;
    }

    public String getPatientName() {
        return patientName;
    }

    public int getAppointmentId() {
        return appointmentId;
    }

    public BillType getBillType() {
        return billType;
    }

    public double getConsultationFee() {
        return consultationFee;
    }

    @Override
    public double baseAmount() {
        return discountedBase;
    }

    public BillSummary summary() {
        return new BillSummary(id, patientName, billType, consultationFee,
                consultationFee - discountedBase, taxAmount(), totalAmount());
    }
}
