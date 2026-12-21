package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.IdGenerator;
import com.airtribe.meditrack.util.Validator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.IntUnaryOperator;

/**
 * Patient CRUD and search.
 *
 * <p>Search is overloaded. Java chooses the method by the parameter types at compile time:
 * searchPatient(int id), searchPatient(String name) and searchPatient(int minAge, int maxAge).
 * Two single-int overloads (id and age) would have the same signature and cannot coexist,
 * so age search takes a range instead.
 */
public class PatientService {

    public static final Comparator<Patient> BY_NAME = Comparator.comparing(Patient::getName, String.CASE_INSENSITIVE_ORDER);
    /** Youngest first. Patients of the same age are ordered by name. */
    public static final Comparator<Patient> BY_AGE = Comparator.comparingInt(Patient::getAge).thenComparing(BY_NAME);

    private final DataStore<Patient> patients;
    private final List<IntUnaryOperator> removalChecks = new ArrayList<>();

    public PatientService(DataStore<Patient> patients) {
        this.patients = patients;
    }

    public Patient add(String name, int age, String phone) {
        Patient patient = new Patient(IdGenerator.getInstance().nextId("patient"), name, age, phone);
        patients.save(patient);
        return patient;
    }

    public Patient getOrThrow(int id) {
        return patients.findById(id)
                .orElseThrow(() -> new InvalidDataException("Patient #" + id + " was not found"));
    }

    public void addHistory(int id, String note) {
        getOrThrow(id).addHistory(note);
    }

    /**
     * Registers a check that runs before a delete. It receives the patient id and returns how many
     * other records still refer to that patient. If any check returns more than zero, the delete is refused.
     * AppointmentService registers one, so a patient who has appointments cannot be deleted.
     */
    public void addRemovalCheck(IntUnaryOperator countReferences) {
        removalChecks.add(Validator.requireNonNull(countReferences, "countReferences"));
    }

    public void remove(int id) {
        getOrThrow(id);
        for (IntUnaryOperator check : removalChecks) {
            int references = check.applyAsInt(id);
            if (references > 0) {
                throw new InvalidDataException("cannot delete patient #" + id + ": " + references
                        + " appointment(s) still refer to this patient (cancelled ones can be purged first)");
            }
        }
        patients.remove(id);
    }

    public List<Patient> listAll() {
        return patients.findAll();
    }

    public List<Patient> listAll(Comparator<? super Patient> order) {
        List<Patient> list = patients.findAll();
        list.sort(order);
        return list;
    }

    /** Average age. Empty when there are no patients. */
    public OptionalDouble averageAge() {
        List<Patient> all = patients.findAll();
        if (all.isEmpty()) {
            return OptionalDouble.empty();
        }
        int total = 0;
        for (Patient p : all) {
            total += p.getAge();
        }
        // Cast one operand to double first (widening). Without the cast, int / int drops the decimals: 3 / 2 is 1.
        return OptionalDouble.of((double) total / all.size());
    }

    /** Search by id: returns 0 or 1 patient, as a list so every search has the same result type. */
    public List<Patient> searchPatient(int id) {
        return patients.findAll(p -> p.getId() == id);
    }

    /** Search by name (case-insensitive, partial match). */
    public List<Patient> searchPatient(String name) {
        return patients.findAll(p -> p.matches(name));
    }

    /** Search by age range, inclusive. */
    public List<Patient> searchPatient(int minAge, int maxAge) {
        if (minAge > maxAge) {
            throw new InvalidDataException("minAge must not be greater than maxAge");
        }
        return patients.findAll(p -> p.getAge() >= minAge && p.getAge() <= maxAge);
    }
}
