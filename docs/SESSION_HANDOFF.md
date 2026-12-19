# MediTrack: Session Handoff

Use this file to resume work in a new session. Read it first, then the README and `docs/Design_Decisions.md`.

## Status

The project is built and runs. All checks pass.

- Clean build: `javac --release 17 -Xlint:all -d out $(find src -name '*.java')` (no warnings)
- Manual tests: `java -cp out com.airtribe.meditrack.test.TestRunner` → **139 passed, 0 failed**
- Console app: tested with scripted input (all menus, `--loadData`, `--reminders`, snapshot save and load)
- Mutation-checked: removing `synchronized` from `DataStore`, or the deserialization filter, makes a test fail
- Git: **no repository yet, nothing committed**

## Location and layout

- Project: `/Users/mahamutha/Desktop/learnings/meditrack`
- Source: `src/main/java/com/airtribe/meditrack/`
  - `Main.java`: console menu (options 1-7), flags `--loadData` and `--reminders`
  - `entity/`: Person (abstract) → Doctor, Patient; Appointment; Bill and BillSummary (immutable); enums Specialization, AppointmentStatus, BillType
  - `service/`: DoctorService, PatientService, AppointmentService, BillingService, BillFactory, AIHelper,
    DataPersistence + CsvTable (Template Method), SnapshotPersistence (serialization),
    AppointmentListener, AppointmentEvent, ConsoleNotifier, ReminderTask (Observer, TimerTask)
  - `util/`: Validator, DateUtil, CSVUtil, IdGenerator (Singleton), DataStore<T>
  - `contract/`: Identifiable, Searchable, Payable, BillingStrategy (named `contract` because `interface` is a reserved word)
  - `exception/`: InvalidDataException, AppointmentNotFoundException
  - `test/TestRunner.java`: manual tests, no JUnit
- Docs: `README.md`, `docs/Setup_Instructions.md`, `docs/JVM_Report.md`, `docs/Design_Decisions.md`, `docs/javadoc/` (generated)
- Sample data: `data/*.csv` (from a scripted demo run)

## Decisions already made

- Brief's `interface` package renamed to `contract` (Java reserved word).
- Billing override point is `Person.billType()`, overridden in `Patient` for seniors (age ≥ 60). Bill creation lives in `BillFactory`.
- Age search is `searchPatient(int minAge, int maxAge)`, because `searchPatient(int)` for id and for age would clash.
- `Patient.clone()` deep-copies the medical history. `Appointment.clone()` deep-copies the patient and shares the doctor on purpose.
- Persistence is CSV, not Java serialization. Names may not contain `,` or `;`. Bills are not saved.
- Doctor/patient not-found errors use `InvalidDataException`.
- Billing: standard 0%, senior 10% off, insurance covers 80%. Tax 18% on the discounted base.
- **Bonus C is rule-based** (`service.AIHelper`, not `util`): keyword rules for specialization, 30-minute slots 09:00-17:00 Mon-Fri.
  Settings are in `Constants`. The starting time is a parameter, so tests are deterministic.
- **Overlap rule:** two appointments for one doctor overlap if their starts are less than 30 minutes apart. `AppointmentService.book` uses it too (it used to reject only identical times).
- Bonus items covered: A (CSV and serialization), B (Singleton, Factory, Strategy, Observer, Template Method), C (rule-based), D (streams).
- Entities are equal by class and id (`MedicalEntity`, `Appointment`). `Appointment` is `Comparable` by time then id. Sort orders are `Comparator` constants on the services.
- `DataStore` is `synchronized` and iterable (iterates a snapshot; `remove()` blocked; `removeIf` uses `Iterator.remove()`).
- `Patient` has a short constructor that chains with `this(...)` to a full one. `averageAge` shows the `(double)` cast.
- Observer: `AppointmentService` is the subject. A failing listener is reported on stderr and does not stop the operation. Reminders: confirmed appointments only, once each.
- Serialization: `data/snapshot.ser` (git-ignored). The loader uses an allow-list `ObjectInputFilter`. Collection fields are declared `ArrayList`.
- Deleting a patient or doctor is refused while any appointment refers to it (`addRemovalCheck`, registered by `AppointmentService`). This fixed the orphan-appointment bug; a regression test covers it.
- Two doc errors of mine were fixed in this round: the JavaDoc command used the wrong source path, and "Known limits" wrongly said completed appointments block bookings.

## Open items

1. **Screenshots:** `java-version.png` (section 2) and `test-results-1/2/3.png` (section 5, TestRunner output, 139 passed) are added. Optional extras: compile output, the app menu, IDE SDK setting. If the tests change, the test screenshots are out of date.
2. **Git:** initialize the repo, create a feature branch, and commit. Nothing has been committed. (Global rule: no commit or push without explicit approval.)
3. **Optional:** a 2-3 minute walkthrough video. The UML diagrams are in `docs/UML_Class_Diagram.md` (Mermaid). They were written by hand from the code and not rendered, because no Mermaid renderer is installed. Check them on GitHub or https://mermaid.live, and fix any syntax error.
4. **After any code change:** regenerate `docs/javadoc` with the command in `docs/Setup_Instructions.md`, and refresh the README sample output if it changed.

All learning objectives in the brief now have code and a test.

## Resume checklist

1. `cd /Users/mahamutha/Desktop/learnings/meditrack`
2. Rebuild and run `TestRunner`. Expect 139 passed.
3. Pick an open item above.
4. Any change to `Patient`, `Appointment`, `AIHelper`, `DataStore`, persistence or the observer should come with a new check in `TestRunner`.
