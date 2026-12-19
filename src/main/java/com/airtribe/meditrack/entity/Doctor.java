package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.util.Validator;

public class Doctor extends Person {

    private static final long serialVersionUID = 1L;

    private Specialization specialization;
    private double consultationFee;

    public Doctor(int id, String name, int age, String phone, Specialization specialization, double consultationFee) {
        super(id, name, age, phone);
        this.specialization = Validator.requireNonNull(specialization, "specialization");
        this.consultationFee = Validator.requireNonNegative(consultationFee, "consultationFee");
    }

    @Override
    public String role() {
        return "Doctor";
    }

    public Specialization getSpecialization() {
        return specialization;
    }

    public void setSpecialization(Specialization specialization) {
        this.specialization = Validator.requireNonNull(specialization, "specialization");
    }

    public double getConsultationFee() {
        return consultationFee;
    }

    public void setConsultationFee(double consultationFee) {
        this.consultationFee = Validator.requireNonNegative(consultationFee, "consultationFee");
    }
}
