package com.airtribe.meditrack;


import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.exception.AppointmentNotFoundException;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.service.AIHelper;
import com.airtribe.meditrack.service.AppointmentService;
import com.airtribe.meditrack.service.BillingService;
import com.airtribe.meditrack.service.ConsoleNotifier;
import com.airtribe.meditrack.service.DataPersistence;
import com.airtribe.meditrack.service.DoctorService;
import com.airtribe.meditrack.service.PatientService;
import com.airtribe.meditrack.service.ReminderTask;
import com.airtribe.meditrack.service.SnapshotPersistence;
import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.DateUtil;


import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Scanner;
import java.util.Timer;


/**
 * Console entry point. Run with {@code java -cp out com.airtribe.meditrack.Main}.
 * Add {@code --loadData} to start with the CSV files from the data/ folder.
 * Add {@code --reminders} to print a reminder when a confirmed appointment starts within the hour.
 */
public class Main {


    private final DataStore<Doctor> doctorStore = new DataStore<>();
    private final DataStore<Patient> patientStore = new DataStore<>();
    private final DataStore<Appointment> appointmentStore = new DataStore<>();
    private final DataStore<Bill> billStore = new DataStore<>();


    private final DoctorService doctorService = new DoctorService(doctorStore);
    private final PatientService patientService = new PatientService(patientStore);
    private final AppointmentService appointmentService =
            new AppointmentService(appointmentStore, patientService, doctorService);
    private final BillingService billingService = new BillingService(billStore, appointmentService);


    private final Path dataDir = DataPersistence.defaultDir();
    private Scanner in;
    private boolean reminders;


    // True when the data in memory matches the saved files, so saving cannot destroy anything unseen.
    private boolean csvInSync;
    private boolean snapshotInSync;

    private Timer reminderTimer;


    public static void main(String[] args) {
        Main app = new Main();
        boolean loadData = false;
        for (String arg : args) {
            if ("--loadData".equals(arg)) {
                loadData = true;
            } else if ("--reminders".equals(arg)) {
                app.reminders = true;
            }
        }
        if (loadData) {
            try {
                DataPersistence.load(app.dataDir, app.doctorStore, app.patientStore, app.appointmentStore);
            } catch (InvalidDataException e) {
                // Stop here. Carrying on with half-loaded data and then saving could overwrite the good files.
                System.err.println("Could not load data from " + app.dataDir.toAbsolutePath() + ": " + e.getMessage());
                if (e.getCause() != null) {
                    System.err.println("  caused by: " + e.getCause().getMessage());
                }
                System.err.println("Fix or remove the file, then start again.");
                System.exit(1);
            }
            app.csvInSync = true;
            System.out.println("Loaded data from " + app.dataDir.toAbsolutePath());
        }
        app.run();
    }


    private void run() {
        System.out.println("MediTrack - Clinic & Appointment Management");
        try (Scanner scanner = new Scanner(System.in)) {
            in = scanner;
            // Observer: the console notifier prints a line for every appointment event.
            appointmentService.addListener(new ConsoleNotifier(System.out));
            if (reminders) {
                // A daemon timer thread, so it never keeps the program alive after the menu exits.
                reminderTimer = new Timer("reminders", true);
                reminderTimer.schedule(new ReminderTask(appointmentService), 0,
                        Constants.REMINDER_CHECK_SECONDS * 1000L);
                System.out.println("Reminders are on: checking every " + Constants.REMINDER_CHECK_SECONDS + " seconds.");
            }
            boolean running = true;
            while (running) {
                printMainMenu();
                String choice = prompt("Choose an option: ");
                try {
                    switch (choice) {
                        case "1": doctorMenu(); break;
                        case "2": patientMenu(); break;
                        case "3": appointmentMenu(); break;
                        case "4": billingMenu(); break;
                        case "5": save(); break;
                        case "6": assistantMenu(); break;
                        case "7": snapshotMenu(); break;
                        case "0":
                            running = false;
                            if (yesNo("Save data before exiting?")) {
                                save();
                            }
                            break;
                        default: System.out.println("Unknown option.");
                    }
                } catch (InvalidDataException | AppointmentNotFoundException e) {
                    // Business errors are shown to the user. The menu keeps running.
                    System.out.println("Error: " + e.getMessage());
                    if (e.getCause() != null) {
                        System.out.println("  caused by: " + e.getCause().getMessage());
                    }
                }
                System.out.println();
            }
        }
        if (reminderTimer != null) {
            reminderTimer.cancel();
        }
        System.out.println("Goodbye.");
    }


    private void printMainMenu() {
        System.out.println("=== Main menu ===");
        System.out.println("1. Doctors");
        System.out.println("2. Patients");
        System.out.println("3. Appointments");
        System.out.println("4. Billing");
        System.out.println("5. Save data to CSV");
        System.out.println("6. Smart assistant (rule-based)");
        System.out.println("7. Binary snapshot (Java serialization)");
        System.out.println("0. Exit");
    }


    // ---------- Doctors ----------


    private void doctorMenu() {
        System.out.println("1. Add doctor  2. List doctors  3. Find by specialization  4. Average fee  5. Search  6. Update fee  7. List by fee  8. List by name  0. Back");
        switch (prompt("Choose: ")) {
            case "1":
                String name = prompt("Name: ");
                int age = readInt("Age: ");
                String phone = prompt("Phone: ");
                Specialization spec = chooseSpecialization();
                Doctor d = doctorService.add(name, age, phone, spec, readDouble("Consultation fee: "));
                System.out.println("Added " + d);
                break;
            case "2":
                doctorService.listAll().forEach(System.out::println);
                break;
            case "3":
                doctorService.findBySpecialization(chooseSpecialization()).forEach(System.out::println);
                break;
            case "4":
                OptionalDouble avg = doctorService.averageFee();
                System.out.println(avg.isPresent() ? String.format("Average fee: %.2f", avg.getAsDouble()) : "No doctors yet.");
                break;
            case "5":
                doctorService.search(prompt("Keyword: ")).forEach(r -> System.out.println(r.searchLabel()));
                break;
            case "6":
                doctorService.updateFee(readInt("Doctor id: "), readDouble("New fee: "));
                System.out.println("Fee updated.");
                break;
            case "7":
                doctorService.listAll(DoctorService.BY_FEE).forEach(System.out::println);
                break;
            case "8":
                doctorService.listAll(DoctorService.BY_NAME).forEach(System.out::println);
                break;
            default:
                break;
        }
    }


    private Specialization chooseSpecialization() {
        Specialization[] values = Specialization.values();
        for (int i = 0; i < values.length; i++) {
            System.out.println((i + 1) + ". " + values[i].getDisplayName());
        }
        int choice = readInt("Specialization number: ");
        if (choice < 1 || choice > values.length) {
            throw new InvalidDataException("choose a number from 1 to " + values.length);
        }
        return values[choice - 1];
    }


    // ---------- Patients ----------


    private void patientMenu() {
        System.out.println("1. Add patient  2. List patients  3. Search by id  4. Search by name  5. Search by age range  6. Add history note  7. Delete  8. Average age  9. List by age  10. List by name  0. Back");
        switch (prompt("Choose: ")) {
            case "1":
                String pName = prompt("Name: ");
                int pAge = readInt("Age: ");
                Patient p = patientService.add(pName, pAge, prompt("Phone: "));
                System.out.println("Added " + p);
                break;
            case "2":
                patientService.listAll().forEach(System.out::println);
                break;
            case "3":
                printResults(patientService.searchPatient(readInt("Patient id: ")));
                break;
            case "4":
                printResults(patientService.searchPatient(prompt("Name contains: ")));
                break;
            case "5":
                printResults(patientService.searchPatient(readInt("Min age: "), readInt("Max age: ")));
                break;
            case "6":
                patientService.addHistory(readInt("Patient id: "), prompt("Note: "));
                System.out.println("Note added.");
                break;
            case "7":
                patientService.remove(readInt("Patient id: "));
                System.out.println("Patient deleted.");
                break;
            case "8":
                OptionalDouble avgAge = patientService.averageAge();
                System.out.println(avgAge.isPresent() ? String.format("Average age: %.1f", avgAge.getAsDouble()) : "No patients yet.");
                break;
            case "9":
                patientService.listAll(PatientService.BY_AGE).forEach(System.out::println);
                break;
            case "10":
                patientService.listAll(PatientService.BY_NAME).forEach(System.out::println);
                break;
            default:
                break;
        }
    }


    // ---------- Appointments ----------


    private void appointmentMenu() {
        System.out.println("1. Book  2. List all  3. Confirm  4. Cancel  5. Complete  6. Doctor analytics  7. List by time  8. Purge cancelled  0. Back");
        switch (prompt("Choose: ")) {
            case "1":
                Appointment a = appointmentService.book(readInt("Patient id: "), readInt("Doctor id: "),
                        DateUtil.parse(prompt("Date and time (yyyy-MM-dd HH:mm): ")));
                System.out.println("Booked " + a);
                break;
            case "2":
                appointmentService.listAll().forEach(System.out::println);
                break;
            case "3":
                appointmentService.confirm(readInt("Appointment id: "));
                System.out.println("Confirmed.");
                break;
            case "4":
                appointmentService.cancel(readInt("Appointment id: "));
                System.out.println("Cancelled.");
                break;
            case "5":
                appointmentService.complete(readInt("Appointment id: "));
                System.out.println("Completed.");
                break;
            case "6":
                Map<String, Long> perDoctor = appointmentService.appointmentsPerDoctor();
                if (perDoctor.isEmpty()) {
                    System.out.println("No appointments yet.");
                }
                perDoctor.forEach((name, count) -> System.out.println("Dr. " + name + ": " + count));
                break;
            case "7":
                appointmentService.listByTime().forEach(System.out::println);
                break;
            case "8":
                if (yesNo("Permanently remove all cancelled appointments?")) {
                    System.out.println("Removed " + appointmentService.purgeCancelled() + " cancelled appointment(s).");
                }
                break;
            default:
                break;
        }
    }


    // ---------- Billing ----------


    private void billingMenu() {
        System.out.println("1. Generate bill  2. List bills  3. Total revenue  0. Back");
        switch (prompt("Choose: ")) {
            case "1":
                Bill bill = billingService.generateBill(readInt("Appointment id: "));
                System.out.println(bill.summary());
                break;
            case "2":
                List<Bill> bills = billingService.listAll();
                bills.forEach(b -> System.out.println(b.summary()));
                break;
            case "3":
                System.out.println(String.format("Total revenue incl. tax: %.2f", billingService.totalRevenue()));
                break;
            default:
                break;
        }
    }


    // ---------- Smart assistant ----------


    private void assistantMenu() {
        System.out.println("1. Recommend a doctor by symptoms  2. Suggest appointment slots  0. Back");
        switch (prompt("Choose: ")) {
            case "1":
                String symptoms = prompt("Describe the symptoms: ");
                System.out.println("Suggested specializations (rule-based, not medical advice):");
                AIHelper.recommendSpecializations(symptoms)
                        .forEach(s -> System.out.println("  - " + s.getDisplayName()));
                List<Doctor> recommended = doctorService.recommend(symptoms);
                if (recommended.isEmpty()) {
                    System.out.println("No registered doctor matches these specializations.");
                }
                recommended.forEach(d -> System.out.println("  " + d + " ("
                        + d.getSpecialization().getDisplayName() + ", fee " + d.getConsultationFee() + ")"));
                break;
            case "2":
                int doctorId = readInt("Doctor id: ");
                int count = readInt("How many slots: ");
                List<LocalDateTime> slots = appointmentService.suggestSlots(doctorId, LocalDateTime.now(), count);
                if (slots.isEmpty()) {
                    System.out.println("No free slots in the next few weeks.");
                }
                slots.forEach(t -> System.out.println("  " + DateUtil.format(t)));
                break;
            default:
                break;
        }
    }


    // ---------- Binary snapshot ----------


    private void snapshotMenu() {
        System.out.println("1. Save snapshot  2. Load snapshot (replaces current data)  0. Back");
        switch (prompt("Choose: ")) {
            case "1":
                if (!snapshotInSync && Files.exists(SnapshotPersistence.defaultFile())
                        && !yesNo("A snapshot already exists at " + SnapshotPersistence.defaultFile().toAbsolutePath()
                        + ". Replace it with the data in memory?")) {
                    System.out.println("Save cancelled. Nothing was changed.");
                    break;
                }

                SnapshotPersistence.save(SnapshotPersistence.defaultFile(), doctorStore, patientStore, appointmentStore);
                snapshotInSync = true;
                System.out.println("Saved to " + SnapshotPersistence.defaultFile().toAbsolutePath());
                break;
            case "2":
                System.out.println("Only load a snapshot file that this program wrote.");
                if (yesNo("Replace all current data with the snapshot?")) {
                    SnapshotPersistence.load(SnapshotPersistence.defaultFile(), doctorStore, patientStore, appointmentStore);
                    snapshotInSync = true;
                    csvInSync = false;  // memory now holds the snapshot so it no longer matches the CSV files
                    // Old bills and reminder marks refer to appointment ids that now mean different appointments.
                    billStore.clear();
                    appointmentService.resetReminders();
                    System.out.println("Loaded " + doctorStore.size() + " doctor(s), " + patientStore.size()
                            + " patient(s), " + appointmentStore.size() + " appointment(s).");
                }
                break;
            default:
                break;
        }
    }


    // ---------- Helpers ----------


    private void save() {
        if (!csvInSync && DataPersistence.hasSavedFiles(dataDir)
                && !yesNo("Saved files already exist in " + dataDir.toAbsolutePath()
                + ". Saving replaces them with the data in memory, which was not loaded from them. Continue?")) {
            System.out.println("Save cancelled. Nothing was changed.");
            return;
        }
        DataPersistence.save(dataDir, doctorStore, patientStore, appointmentStore);
        csvInSync = true;
        System.out.println("Saved to " + dataDir.toAbsolutePath());
    }


    private void printResults(List<Patient> results) {
        if (results.isEmpty()) {
            System.out.println("No matching patients.");
        }
        results.forEach(System.out::println);
    }


    private String prompt(String text) {
        System.out.print(text);
        return in.hasNextLine() ? in.nextLine().trim() : "0";
    }


    private int readInt(String text) {
        String value = prompt(text);
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new InvalidDataException("'" + value + "' is not a whole number", e);
        }
    }


    private double readDouble(String text) {
        String value = prompt(text);
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new InvalidDataException("'" + value + "' is not a number", e);
        }
    }


    private boolean yesNo(String question) {
        return prompt(question + " (y/n): ").equalsIgnoreCase("y");
    }
}
