package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.util.Validator;

import java.util.ArrayList;
import java.util.List;

/**
 * A patient. Implements Cloneable, so a deep copy can be made (see clone()).
 */
public class Patient extends Person implements Cloneable {

    private static final long serialVersionUID = 1L;

    // ArrayList, not List: the field type itself is Serializable.
    private ArrayList<String> medicalHistory;

    /** Constructor chaining: this short form calls the full constructor below with an empty history. */
    public Patient(int id, String name, int age, String phone) {
        this(id, name, age, phone, new ArrayList<>());
    }

    /** The full constructor. Each note is validated, and the list is copied so the caller keeps no link to it. */
    public Patient(int id, String name, int age, String phone, List<String> medicalHistory) {
        super(id, name, age, phone);
        this.medicalHistory = new ArrayList<>();
        for (String note : medicalHistory) {
            this.medicalHistory.add(Validator.requireText(note, "medical history note"));
        }
    }

    @Override
    public String role() {
        return "Patient";
    }

    /** Overrides Person.billType(): patients aged SENIOR_AGE or more get the senior discount. */
    @Override
    public BillType billType() {
        return getAge() >= Constants.SENIOR_AGE ? BillType.SENIOR_CITIZEN : BillType.STANDARD;
    }

    /** Returns a copy, so the caller cannot change the internal list. */
    public List<String> getMedicalHistory() {
        return new ArrayList<>(medicalHistory);
    }

    public void addHistory(String note) {
        medicalHistory.add(Validator.requireText(note, "medical history note"));
    }

    /**
     * Deep copy: the medical history list is copied too. Strings are immutable,
     * so copying the list is enough. Without this, the clone would share the list with the original (shallow copy).
     */
    @Override
    public Patient clone() {
        try {
            Patient copy = (Patient) super.clone();
            copy.medicalHistory = new ArrayList<>(this.medicalHistory);
            return copy;
        } catch (CloneNotSupportedException e) {
            // Cannot happen: this class implements Cloneable.
            throw new AssertionError("Patient implements Cloneable", e);
        }
    }
}
