package com.airtribe.meditrack.entity;

/**
 * Immutable summary of a bill. Thread-safe by design: the class is final, every field is final,
 * and there are no setters, so once built it cannot change, even when shared between threads.
 */
public final class BillSummary {

    private final int billId;
    private final String patientName;
    private final BillType billType;
    private final double consultationFee;
    private final double discount;
    private final double tax;
    private final double total;

    public BillSummary(int billId, String patientName, BillType billType,
                       double consultationFee, double discount, double tax, double total) {
        this.billId = billId;
        this.patientName = patientName;
        this.billType = billType;
        this.consultationFee = consultationFee;
        this.discount = discount;
        this.tax = tax;
        this.total = total;
    }

    public int getBillId() {
        return billId;
    }

    public String getPatientName() {
        return patientName;
    }

    public BillType getBillType() {
        return billType;
    }

    public double getConsultationFee() {
        return consultationFee;
    }

    public double getDiscount() {
        return discount;
    }

    public double getTax() {
        return tax;
    }

    public double getTotal() {
        return total;
    }

    @Override
    public String toString() {
        return String.format("Bill #%d for %s [%s]: fee %.2f, discount %.2f, tax %.2f, total %.2f",
                billId, patientName, billType, consultationFee, discount, tax, total);
    }
}
