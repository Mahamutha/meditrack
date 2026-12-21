package com.airtribe.meditrack.service;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.IdGenerator;

import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Java serialization: saves the whole object graph in one binary file and reads it back.
 *
 * <p>Unlike CSV, the links between objects survive. After loading, an appointment's patient is the
 * same object as the patient in the patient list, because serialization writes each object once.
 *
 * <p>Deserializing a file can run code from the classes it names, so reading a file from an
 * untrusted source is dangerous. This class accepts only this project's classes, a few java.util,
 * java.time and java.lang classes, and rejects everything else. Even so, load only files this program wrote.
 */
public final class SnapshotPersistence {

    private static final ObjectInputFilter ALLOW_LIST = ObjectInputFilter.Config.createFilter(
            "com.airtribe.meditrack.**;java.util.*;java.time.*;java.lang.*;!*");

    private SnapshotPersistence() {
    }

    public static Path defaultFile() {
        return Paths.get(Constants.DATA_DIR, Constants.SNAPSHOT_FILE);
    }

    /** The three lists that are written together, so shared objects are written once. */
    private static final class Snapshot implements Serializable {
        private static final long serialVersionUID = 1L;

        private final ArrayList<Doctor> doctors;
        private final ArrayList<Patient> patients;
        private final ArrayList<Appointment> appointments;

        private Snapshot(ArrayList<Doctor> doctors, ArrayList<Patient> patients, ArrayList<Appointment> appointments) {
            this.doctors = doctors;
            this.patients = patients;
            this.appointments = appointments;
        }
    }

    public static void save(Path file, DataStore<Doctor> doctors, DataStore<Patient> patients,
                            DataStore<Appointment> appointments) {
        Snapshot snapshot = new Snapshot(new ArrayList<>(doctors.findAll()),
                new ArrayList<>(patients.findAll()), new ArrayList<>(appointments.findAll()));
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            try (OutputStream raw = Files.newOutputStream(file);
                 ObjectOutputStream out = new ObjectOutputStream(raw)) {
                out.writeObject(snapshot);
            }
        } catch (IOException e) {
            throw new InvalidDataException("could not write snapshot " + file, e);
        }
    }

    /** Replaces the contents of the three stores with the saved snapshot. */
    public static void load(Path file, DataStore<Doctor> doctors, DataStore<Patient> patients,
                            DataStore<Appointment> appointments) {
        if (!Files.exists(file)) {
            throw new InvalidDataException("no snapshot file at " + file);
        }
        Snapshot snapshot;
        try (InputStream raw = Files.newInputStream(file);
             ObjectInputStream in = new ObjectInputStream(raw)) {
            in.setObjectInputFilter(ALLOW_LIST);
            Object read = in.readObject();
            if (!(read instanceof Snapshot)) {
                throw new InvalidDataException("file does not contain a MediTrack snapshot");
            }
            snapshot = (Snapshot) read;
        } catch (IOException | ClassNotFoundException e) {
            // The filter rejects unknown classes with an InvalidClassException, which is an IOException.
            throw new InvalidDataException("could not read snapshot " + file, e);
        }

        doctors.clear();
        patients.clear();
        appointments.clear();
        int lastDoctor = 0;
        int lastPatient = 0;
        int lastAppointment = 0;
        for (Doctor d : snapshot.doctors) {
            doctors.save(d);
            lastDoctor = Math.max(lastDoctor, d.getId());
        }
        for (Patient p : snapshot.patients) {
            patients.save(p);
            lastPatient = Math.max(lastPatient, p.getId());
        }
        for (Appointment a : snapshot.appointments) {
            appointments.save(a);
            lastAppointment = Math.max(lastAppointment, a.getId());
        }
        IdGenerator.getInstance().ensureAtLeast("doctor", lastDoctor);
        IdGenerator.getInstance().ensureAtLeast("patient", lastPatient);
        IdGenerator.getInstance().ensureAtLeast("appointment", lastAppointment);
    }
}
