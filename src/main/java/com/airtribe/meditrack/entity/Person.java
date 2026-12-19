package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.util.Validator;

/**
 * A person with age and phone. Doctor and Patient extend this class.
 * Inheritance is used here for the shared data; behaviour that differs is overridden in subclasses.
 */
public abstract class Person extends MedicalEntity {

    private static final long serialVersionUID = 1L;

    private int age;
    private String phone;

    protected Person(int id, String name, int age, String phone) {
        super(id, name);
        this.age = Validator.requireAge(age);
        this.phone = Validator.requirePhone(phone);
    }

    public int getAge() {
        return age;
    }

    public void setAge(int age) {
        this.age = Validator.requireAge(age);
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = Validator.requirePhone(phone);
    }

    /**
     * Override point for billing. Subclasses change the result, and the caller
     * gets the right answer through dynamic dispatch. Default: standard billing.
     */
    public BillType billType() {
        return BillType.STANDARD;
    }
}
