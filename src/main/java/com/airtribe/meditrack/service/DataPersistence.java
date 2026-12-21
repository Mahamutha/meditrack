package com.airtribe.meditrack.service;


import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.IdGenerator;


import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;


/**
 * Saves and loads doctors, patients and appointments as CSV files.
 * Bills are not saved, so they are lost when the program exits.
 * The shared load and save steps are in CsvTable (Template Method); this class supplies the three tables.
 */
public final class DataPersistence {


    private DataPersistence() {
    }


    public static Path defaultDir() {
        return Paths.get(Constants.DATA_DIR);
    }


    /** True if any of the three CSV files already exists in the folder. */
    public static boolean hasSavedFiles(Path dir) {
        return Files.exists(dir.resolve(Constants.DOCTORS_FILE))
                || Files.exists(dir.resolve(Constants.PATIENTS_FILE))
                || Files.exists(dir.resolve(Constants.APPOINTMENTS_FILE));
    }

    public static void save(Path dir, DataStore<Doctor> doctors, DataStore<Patient> patients,
                            DataStore<Appointment> appointments) {
        new DoctorTable(doctors).save(dir.resolve(Constants.DOCTORS_FILE));
        new PatientTable(patients).save(dir.resolve(Constants.PATIENTS_FILE));
        new AppointmentTable(appointments, patients, doctors).save(dir.resolve(Constants.APPOINTMENTS_FILE));
    }


    /**
     * Loads all three files into the stores. Missing files mean "nothing saved yet".
     * Doctors and patients load first, because appointments refer to them by id.
     */
    public static void load(Path dir, DataStore<Doctor> doctors, DataStore<Patient> patients,
                            DataStore<Appointment> appointments) {
        int lastDoctor = new DoctorTable(doctors).load(dir.resolve(Constants.DOCTORS_FILE));
        int lastPatient = new PatientTable(patients).load(dir.resolve(Constants.PATIENTS_FILE));
        int lastAppointment = new AppointmentTable(appointments, patients, doctors)
                .load(dir.resolve(Constants.APPOINTMENTS_FILE));
        IdGenerator.getInstance().ensureAtLeast("doctor", lastDoctor);
        IdGenerator.getInstance().ensureAtLeast("patient", lastPatient);
        IdGenerator.getInstance().ensureAtLeast("appointment", lastAppointment);
    }


    private static final class DoctorTable extends CsvTable<Doctor> {


        DoctorTable(DataStore<Doctor> store) {
            super("doctor", store);
        }


        @Override
        protected Doctor parse(List<String> f) {
            return new Doctor(Integer.parseInt(f.get(0)), f.get(1), Integer.parseInt(f.get(2)),
                    f.get(3), Specialization.valueOf(f.get(4)), Double.parseDouble(f.get(5)));
        }


        @Override
        protected String[] toFields(Doctor d) {
            return new String[]{String.valueOf(d.getId()), d.getName(), String.valueOf(d.getAge()),
                    d.getPhone(), d.getSpecialization().name(), String.valueOf(d.getConsultationFee())};
        }
    }


    private static final class PatientTable extends CsvTable<Patient> {


        PatientTable(DataStore<Patient> store) {
            super("patient", store);
        }


        @Override
        protected Patient parse(List<String> f) {
            List<String> notes = new ArrayList<>();
            for (String note : f.get(4).split(";")) {
                if (!note.isBlank()) {
                    notes.add(note);
                }
            }
            // Uses the full constructor, so the history is validated in one place.
            return new Patient(Integer.parseInt(f.get(0)), f.get(1), Integer.parseInt(f.get(2)), f.get(3), notes);
        }


        @Override
        protected String[] toFields(Patient p) {
            return new String[]{String.valueOf(p.getId()), p.getName(), String.valueOf(p.getAge()),
                    p.getPhone(), String.join(";", p.getMedicalHistory())};
        }
    }


    private static final class AppointmentTable extends CsvTable<Appointment> {


        private final DataStore<Patient> patients;
        private final DataStore<Doctor> doctors;


        AppointmentTable(DataStore<Appointment> store, DataStore<Patient> patients, DataStore<Doctor> doctors) {
            super("appointment", store);
            this.patients = patients;
            this.doctors = doctors;
        }


        @Override
        protected Appointment parse(List<String> f) {
            Patient patient = patients.findById(Integer.parseInt(f.get(1)))
                    .orElseThrow(() -> new InvalidDataException("unknown patient id " + f.get(1)));
            Doctor doctor = doctors.findById(Integer.parseInt(f.get(2)))
                    .orElseThrow(() -> new InvalidDataException("unknown doctor id " + f.get(2)));
            Appointment a = new Appointment(Integer.parseInt(f.get(0)), patient, doctor, DateUtil.parse(f.get(3)));
            replayStatus(a, AppointmentStatus.valueOf(f.get(4)));
            return a;
        }


        @Override
        protected String[] toFields(Appointment a) {
            return new String[]{String.valueOf(a.getId()), String.valueOf(a.getPatient().getId()),
                    String.valueOf(a.getDoctor().getId()), DateUtil.format(a.getDateTime()), a.getStatus().name()};
        }
    }


    /** Re-applies a saved status through the public methods, so the lifecycle rules still apply. */
    private static void replayStatus(Appointment a, AppointmentStatus saved) {
        switch (saved) {
            case PENDING:
                break;
            case CONFIRMED:
                a.confirm();
                break;
            case COMPLETED:
                a.confirm();
                a.complete();
                break;
            case CANCELLED:
                a.cancel();
                break;
            default:
                throw new IllegalStateException("unknown status " + saved);
        }
    }
}
