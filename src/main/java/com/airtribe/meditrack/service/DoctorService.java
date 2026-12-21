package com.airtribe.meditrack.service;

import com.airtribe.meditrack.contract.Searchable;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.IdGenerator;
import com.airtribe.meditrack.util.Validator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.IntUnaryOperator;
import java.util.stream.Collectors;

public class DoctorService {

    /** Ready-made sort orders. A Comparator says how to order two doctors. */
    public static final Comparator<Doctor> BY_FEE = Comparator.comparingDouble(Doctor::getConsultationFee);
    public static final Comparator<Doctor> BY_NAME = Comparator.comparing(Doctor::getName, String.CASE_INSENSITIVE_ORDER);

    private final DataStore<Doctor> doctors;
    private final List<IntUnaryOperator> removalChecks = new ArrayList<>();

    public DoctorService(DataStore<Doctor> doctors) {
        this.doctors = doctors;
    }

    public Doctor add(String name, int age, String phone, Specialization specialization, double fee) {
        Doctor doctor = new Doctor(IdGenerator.getInstance().nextId("doctor"),
                name, age, phone, specialization, fee);
        doctors.save(doctor);
        return doctor;
    }

    public Doctor getOrThrow(int id) {
        return doctors.findById(id)
                .orElseThrow(() -> new InvalidDataException("Doctor #" + id + " was not found"));
    }

    public void updateFee(int id, double fee) {
        getOrThrow(id).setConsultationFee(fee);
    }

    /** Same idea as PatientService.addRemovalCheck: a doctor who has appointments cannot be deleted. */
    public void addRemovalCheck(IntUnaryOperator countReferences) {
        removalChecks.add(Validator.requireNonNull(countReferences, "countReferences"));
    }

    public void remove(int id) {
        getOrThrow(id);
        for (IntUnaryOperator check : removalChecks) {
            int references = check.applyAsInt(id);
            if (references > 0) {
                throw new InvalidDataException("cannot delete doctor #" + id + ": " + references
                        + " appointment(s) still refer to this doctor (cancelled ones can be purged first)");
            }
        }
        doctors.remove(id);
    }

    public List<Doctor> listAll() {
        return doctors.findAll();
    }

    /** Lists doctors in the order the Comparator gives. Equal doctors keep insertion order (the sort is stable). */
    public List<Doctor> listAll(Comparator<? super Doctor> order) {
        List<Doctor> list = doctors.findAll();
        list.sort(order);
        return list;
    }

    /** Stream filter by specialization. */
    public List<Doctor> findBySpecialization(Specialization specialization) {
        return doctors.findAll(d -> d.getSpecialization() == specialization);
    }

    /** Stream analytics: average consultation fee across all doctors. */
    public OptionalDouble averageFee() {
        return doctors.findAll().stream().mapToDouble(Doctor::getConsultationFee).average();
    }

    /** Doctors for the symptoms, best-matching specialization first, cheaper fee first within a specialization. */
    public List<Doctor> recommend(String symptoms) {
        return AIHelper.recommendDoctors(symptoms, doctors.findAll());
    }

    /** Dynamic search: returns any doctor that matches the keyword. Uses the Searchable interface. */
    public List<Searchable> search(String keyword) {
        return doctors.findAll(d -> d.matches(keyword)).stream()
                .map(d -> (Searchable) d)
                .collect(Collectors.toList());
    }
}
