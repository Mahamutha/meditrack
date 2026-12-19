# MediTrack: Clinic & Appointment Management

A console application in plain Java for a small clinic. It manages doctors, patients, appointments and bills,
and saves its data as CSV files. There is no framework and no external library. Only the JDK is needed.

## Features

- **Doctors:** add, list, find by specialization, average consultation fee (streams), search, update fee.
- **Patients:** add, list, delete (refused while the patient has appointments), add medical history notes, search by ID, by name, or by age range.
- **Appointments:** book, list, confirm, cancel, complete, and count appointments per doctor (streams).
  Each appointment follows a lifecycle (PENDING → CONFIRMED → COMPLETED, or CANCELLED), enforced by the `AppointmentStatus` enum.
- **Billing:** one bill per appointment. Seniors (60 and over) get a 10% discount. Tax is 18%. Revenue total (streams).
- **Persistence (bonus A):** save to and load from CSV with `--loadData`. Uses try-with-resources and exception chaining.
- **Design patterns (bonus B):** Singleton (`IdGenerator`), Factory (`BillFactory`), Strategy (`BillType`),
  Observer (`AppointmentListener`) and Template Method (`CsvTable`).
- **Notifications (Observer):** every booking, confirmation, cancellation and completion prints a `[notify]` line.
  With `--reminders`, a `TimerTask` on a timer thread prints a reminder once for each confirmed appointment that starts within the hour.
- **Binary snapshot (Java serialization):** menu option 7 saves and loads all data in one file. Loading accepts only this project's classes.
- **Sorting:** doctors by fee or name, patients by age or name, appointments by time (`Comparator` and `Comparable`).
- **Smart assistant (bonus C, rule-based):** suggests a specialization and doctors from symptom keywords, and suggests
  free appointment slots (30-minute slots, 09:00 to 17:00, Monday to Friday). It uses fixed rules, not a machine-learning model.
- **Streams (bonus D):** filter by specialization, average fee, appointments per doctor, revenue total.

## Package structure

```
src/main/java/com/airtribe/meditrack/
├── Main.java                  console menu (entry point)
├── constants/Constants.java   tax rate, file names; static initialization block
├── entity/                    Person (abstract), Doctor, Patient, Appointment, Bill, BillSummary (immutable),
│                              MedicalEntity (abstract), Specialization, AppointmentStatus, BillType (enums)
├── service/                   DoctorService, PatientService, AppointmentService, BillingService,
│                              BillFactory, DataPersistence + CsvTable (CSV, Template Method),
│                              SnapshotPersistence (serialization), AIHelper (rule-based assistant),
│                              AppointmentListener, AppointmentEvent, ConsoleNotifier, ReminderTask (Observer)
├── util/                      Validator, DateUtil, CSVUtil, IdGenerator (Singleton), DataStore<T> (generic)
├── exception/                 InvalidDataException, AppointmentNotFoundException
├── contract/                  Identifiable, Searchable, Payable (interfaces), BillingStrategy (Strategy)
└── test/TestRunner.java       manual tests (no JUnit)
docs/
├── Setup_Instructions.md
├── JVM_Report.md
└── Design_Decisions.md
data/                          sample CSV files, read by --loadData (menu option 7 creates snapshot.ser here; git ignores it)
```

The brief named a package `interface`. That is a reserved word in Java, so the package is called `contract`.
See `docs/Design_Decisions.md`.

## Setup and run

Requires **JDK 17 or newer**. See `docs/Setup_Instructions.md` for installation.

```bash
cd meditrack
javac --release 17 -Xlint:all -d out $(find src -name '*.java')

java -cp out com.airtribe.meditrack.Main --loadData   # start with the data in data/
java -cp out com.airtribe.meditrack.Main --reminders   # also print reminders for appointments starting within the hour
java -cp out com.airtribe.meditrack.Main < docs/demo_input.txt   # scripted demo of every feature, no typing needed
java -cp out com.airtribe.meditrack.Main              # start with empty data
java -cp out com.airtribe.meditrack.test.TestRunner   # run the manual tests
```

The app saves to `data/` when you choose option 5 or save on exit. Saving overwrites the three CSV files.

## Demo

Condensed from a real scripted session. The lines are copied from the run, with a few removed and `[...]` comments added:

```
=== Main menu ===
1. Doctors  2. Patients  3. Appointments  4. Billing  5. Save data to CSV  0. Exit

Added Doctor #1 Anita Sharma                   [after: name, age, phone, specialization 1, fee 800]
Added Patient #1 Ravi Kumar                    [a 67-year-old: senior billing applies]
Booked Appointment #1 Ravi Kumar with Anita Sharma at 2026-12-01T10:00 [PENDING]
Confirmed.
Bill #1 for Ravi Kumar [SENIOR_CITIZEN]: fee 800.00, discount 80.00, tax 129.60, total 849.60
Dr. Anita Sharma: 1                            [appointments per doctor, a stream count]
Saved to /…/meditrack/data
```

Error messages, as the code produces them (not captured from a run). The menu keeps running after each one:

```
Error: Dr. Vikram Rao already has an appointment within 30 minutes of 2026-12-01T10:15   [overlap rejected]
Error: cannot change appointment #1 from COMPLETED to CANCELLED         [lifecycle rule]
Error: 'abc' is not a whole number
  caused by: For input string: "abc"
```

The smart assistant (main menu option 6), copied from a real run with the sample data:

```
Describe the symptoms: chest pain and palpitations
Suggested specializations (rule-based, not medical advice):
  - Cardiology
  - General Physician
  Doctor #2 Vikram Rao (Cardiology, fee 1200.0)
  Doctor #1 Anita Sharma (General Physician, fee 800.0)

Doctor id: 1   How many slots: 3
  2026-12-21 09:00
  2026-12-21 09:30
  2026-12-21 10:00
```

The slot dates depend on the day you run it, because suggestions start from the current time.

Loading the saved data with `--loadData` shows the appointment statuses restored from the file:

```
Loaded data from /…/meditrack/data
Appointment #1 Ravi Kumar with Anita Sharma at 2026-12-01T10:00 [CONFIRMED]
Appointment #2 Meena Iyer with Vikram Rao at 2026-12-01T11:00 [PENDING]
```

## Tests

```
java -cp out com.airtribe.meditrack.test.TestRunner
...
139 passed, 0 failed
```

The runner covers validation, encapsulation and immutability (with reflection), inheritance and overriding,
overloading, deep and shallow cloning, enum lifecycle rules, the billing strategy and factory,
services and streams, the rule-based assistant (keyword rules, tie-breaking, slot rounding, weekends, cancelled
appointments, booking overlap), CSV round trip with corrupt-line handling, and 8 threads creating unique IDs.
The assistant tests use fixed dates, so they do not depend on the day they run.

Newer checks cover `equals`/`hashCode`, sorting, the iterator and `removeIf`, constructor chaining, the observer
(event order, removed and failing listeners, one reminder per appointment), a serialization round trip that keeps object
links, rejection of a file with a class outside the allow-list, and 8 writers plus a reader on the synchronized store.
Two of these were mutation-checked: removing `synchronized` from `DataStore`, or removing the deserialization filter, makes a test fail.

## Notes on what the brief asked for

- **Immutable class:** `BillSummary` and `Bill`. The test checks that every field is `final`.
- **Deep copy:** `Patient.clone()` and `Appointment.clone()`. The doctor is shared on purpose.
- **Static blocks:** `Constants` and the `IdGenerator` holder.
- **Concurrency:** `AtomicInteger` in `IdGenerator`, `synchronized` methods in `DataStore`, and a `TimerTask` for reminders.
- **Not included:** walkthrough video (optional). Search is keyword-based through `Searchable`.
- **Bonus C is rule-based**, as the brief asks. `AIHelper` is in `service`, not `util` (see `docs/Design_Decisions.md`).

## Documentation

- `docs/Setup_Instructions.md`: JDK install and run commands, with a screenshot of the Java version.
- `docs/JVM_Report.md`: class loader, runtime data areas, execution engine, JIT vs interpreter, WORA.
- `docs/Design_Decisions.md`: package choices, patterns, cloning, error handling, persistence, known limits.
- `docs/UML_Class_Diagram.md`: class diagrams (Mermaid, shown as pictures on GitHub).
- `docs/javadoc/index.html`: generated API documentation. Regenerate it after code changes with the command in `docs/Setup_Instructions.md`.
