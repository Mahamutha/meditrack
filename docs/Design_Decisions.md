# Design Decisions


## Packages


The brief lists a package named `interface`. **That name is not allowed in Java**, because `interface` is a reserved keyword. The contracts (`Identifiable`, `Searchable`, `Payable`, `BillingStrategy`) are therefore in the package `contract`. The rest of the structure matches the brief.


The brief lists `AIHelper` in `util` (optional). It is in `service`, because it works with `Doctor` and `Appointment`,
and `util` does not depend on `entity` in this project.


Dependency direction:


```
Main  ->  service  ->  entity, util, contract, exception
entity -> contract, util, exception, constants
util   -> contract, exception, constants
```


`entity` does not depend on `service`. This matters because `BillFactory` lives in `service`, and `Patient` only names the `BillType` enum (in `entity`), not the factory.


## Class design


| Requirement | Where | Notes |
|---|---|---|
| Encapsulation, validated setters | `Person`, `Doctor`, `Patient` | Every setter calls `Validator` first, so an invalid object cannot be created |
| Inheritance with `super` | `MedicalEntity` → `Person` → `Doctor`, `Patient` | The constructors chain upward |
| Abstract class | `MedicalEntity` (abstract `role()`), `Person` (abstract) | |
| Interfaces with default methods | `Payable` (`taxAmount()`, `totalAmount()`), `Searchable` (`searchLabel()`) | Each default is shared code |
| Overriding and dynamic dispatch | `Patient.billType()` overrides `Person.billType()` | `BillingService` calls `patient.billType()` through the `Person` type, so the right answer is picked at run time |
| Overloading | `PatientService.searchPatient(...)` | See the note below |
| Immutability | `Bill`, `BillSummary` | All fields are `final`, no setters. The unit test checks this with reflection |
| Enums | `Specialization`, `AppointmentStatus`, `BillType` | `AppointmentStatus.canMoveTo()` holds the lifecycle rules. `BillType` implements the strategy |
| Static initialization | `Constants` (static block), `IdGenerator.Holder` | |
| `equals` / `hashCode` | `MedicalEntity`, `Appointment` | Equal when same class and same id. The id is final, so the hash code never changes. A clone equals its original |
| `Comparable` | `Appointment` | Natural order is date and time, then id. This agrees with `equals`, because the same id means the same booking |
| `Comparator` | `DoctorService.BY_FEE`, `BY_NAME`, `PatientService.BY_AGE`, `BY_NAME` | A caller chooses the order: `listAll(DoctorService.BY_FEE)`. `BY_AGE` falls back to the name on a tie |
| `Iterator` / `Iterable` | `DataStore` | The store works in for-each. It iterates a snapshot, so changing the store in the loop is safe. `removeIf` uses `Iterator.remove()` |
| Constructor chaining | `Patient` | The short constructor calls `this(...)` with an empty history, and the full one validates and copies the history |
| Primitive casting | `PatientService.averageAge` | `(double) total / count` avoids integer division, which would turn 1.5 into 1 |


**Why the billing override is `billType()`, not `generateBill()`.** The brief asks for `generateBill()` to be overridden. Here, the part that differs between patients is which billing *type* applies. The bill-building code is shared and lives in `BillFactory`. A subclass therefore only needs to say which type it uses. This keeps the logic in one place.


**Why there are no two `searchPatient(int)` methods.** A search by ID and a search by age would both have the signature `searchPatient(int)`. Java cannot tell two methods with the same parameter types apart. Age search therefore takes a range, `searchPatient(int minAge, int maxAge)`, which also has a different parameter list.


## Cloning


- `Patient.clone()` is a **deep copy**. The `medicalHistory` list is copied. The strings inside are immutable, so copying the list is enough.
- `Appointment.clone()` is a **deep copy of the patient** but a **shared doctor**. A doctor is a shared resource that the clinic manages in one place. Copying the doctor would give an appointment a stale fee.
- Without the deep copy, `super.clone()` would copy only references (a **shallow** copy), so the clone and the original would share the same history list. The unit test changes the clone and checks that the original is unchanged.


## Design patterns


| Pattern | Where | Notes |
|---|---|---|
| **Singleton** (lazy holder) | `util.IdGenerator` | One generator for the whole application. The holder is initialized the first time it is used |
| **Factory** | `service.BillFactory` | The one place that creates `Bill` objects. Callers pass a `BillType` or a patient |
| **Strategy** | `contract.BillingStrategy`, `entity.BillType` | Each bill type is a discount rule. Adding a type means adding one enum constant, with no `if` chain |
| **Observer** | `service.AppointmentListener`, `AppointmentEvent`, `ConsoleNotifier` | `AppointmentService` is the subject. Listeners are added and removed at run time. One failing listener does not stop the booking or the other listeners |
| **Template Method** | `service.CsvTable` | `load` and `save` fix the steps (read, parse, wrap errors with the bad line, store). The doctor, patient and appointment tables supply only `parse` and `toFields` |
| Generic storage | `util.DataStore<T extends Identifiable>` | Reused for doctors, patients, appointments and bills |


All five patterns named in the brief are used. The bonus items covered are A (file I/O), B (design patterns), C (rule-based assistant) and D (streams).


**Observer details.** Listeners live in a `CopyOnWriteArrayList`, which is safe to loop over while another thread adds or removes a listener. Events are sent after the change is made. `sendReminders(now, minutes)` takes the time as a parameter, and a concurrent set of already-reminded ids makes each appointment get one reminder, even if two threads call it. Only CONFIRMED appointments get reminders.


## Smart assistant (bonus C)


`service.AIHelper` is rule-based. It has no machine-learning model, no network call and no API key.


- **Doctor recommendation.** Each specialization has a fixed keyword list. The text is lower-cased and reduced to letters,
  and a keyword matches only as a whole word, with an optional plural ("rash" matches "rashes" but not "crash").
  Specializations are ranked by the number of keywords found. On a tie, a specialist comes before the General Physician,
  and the General Physician is always the last fallback. Doctors are then listed by rank, and by lower fee within a specialization.
  The output says that it is not medical advice.
- **Slot suggestion.** Slots are `SLOT_MINUTES` (30) long, from `CLINIC_START_HOUR` (9) to `CLINIC_END_HOUR` (17),
  on `WORKING_DAYS` (Monday to Friday), looking `SLOT_SEARCH_DAYS` (14) days ahead. All five values are in `Constants`.
  The starting time is rounded up to the next slot. Cancelled and completed appointments do not block a slot.
- **Overlap rule.** An appointment lasts one slot. Two appointments overlap if their start times are less than 30 minutes apart.
  `AppointmentService.book` uses the same rule (`DateUtil.overlaps`), so a suggested slot is never rejected by booking.
  This changed an earlier behavior: before, only an identical start time was rejected.
- **No clock inside.** `suggestSlots` takes the starting time as a parameter, so the tests use fixed dates and give the same result every day. `Main` passes `LocalDateTime.now()`.
- **A real model** could replace the keyword rules later. `recommendSpecializations(String)` is the single place to change.


## Concurrency


- `IdGenerator` uses `ConcurrentHashMap` and `AtomicInteger`. A test runs 8 threads that each take 2000 ids and checks that all 16000 are unique.
- `BillSummary` is thread-safe because it is immutable, so it can be shared without locks.
- `DataStore` methods are `synchronized`. With `--reminders`, the timer thread reads the store while the menu thread changes it, and an unsynchronized `LinkedHashMap` can lose entries or throw. A test runs 8 writers and a reader together. It fails every time if `synchronized` is removed.
- `ReminderTask extends TimerTask` runs on a daemon `java.util.Timer` thread, so it never keeps the program alive. It catches `RuntimeException`, because an exception that escapes `run()` ends the timer thread for good.
- Calling one `synchronized` store method from another thread waits for the lock. The store is small and the methods are short, so this is not a problem here. A larger system would use finer locks or a concurrent collection.


## Deleting patients and doctors


An appointment holds a reference to its patient and its doctor, and a saved file refers to them by id. If a patient was deleted while an appointment still referred to them, the next load would fail with `unknown patient id`. Deletes are therefore refused while any appointment refers to the record.


- **Refuse, not cascade.** Deleting a patient together with their appointments would silently destroy history that billing and reports rely on. A clear error is easier to act on.
- **How it is wired.** `PatientService` and `DoctorService` accept removal checks (`addRemovalCheck`). Each check gets the id and returns how many records still refer to it. `AppointmentService` registers one for each when it is created, so a stack that uses appointments is protected without extra code in the menu. The services do not need to know about appointments, which avoids a circular dependency.
- **Order of checks.** An unknown id still reports "was not found". The reference check runs only for ids that exist.
- **Limit.** A `PatientService` that is used without any `AppointmentService` has no checks, and deletes freely. In this app, `Main` always creates both.


## Error handling


- `InvalidDataException` (runtime) is thrown for bad input and broken rules. The brief asked for validation, and a runtime exception keeps setters and lambdas simple.
- `AppointmentNotFoundException` is thrown when an appointment ID is unknown.
- A missing doctor or patient throws `InvalidDataException` with a clear message. The brief listed only the two exceptions above, so no extra exception class was added for these.
- The menu catches the two exception types, prints the message, and keeps running. Exceptions that are chained (for example a parse error) print their cause too.
- File I/O errors are caught, then re-thrown with the original `IOException` attached as the cause (exception chaining).


## Persistence (bonus A)


- **CSV is the main format.** CSV files can be read and edited by hand. Java serialization is offered as a second format (see below).
- Fields are separated by commas, so names may not contain `,` or `;`. `Validator` enforces this. Medical history notes are joined with `;`.
- Appointments store the patient and doctor IDs. On load, the references are rebuilt from the loaded doctors and patients, and an unknown ID is an error.
- Status is restored by calling `confirm()`, `complete()` or `cancel()` in order, so the lifecycle rules still apply to loaded data.
- Bills are not saved, so they are lost when the program exits. After a restart, a completed appointment can be billed again.
- `IdGenerator.ensureAtLeast` is called after loading, so new IDs do not clash with loaded ones.
- The three CSV files share one load and save routine in `CsvTable` (Template Method), so a bad line is always reported the same way: `bad doctor line: ...` with the original error as the cause.


## Java serialization snapshot


- `SnapshotPersistence` writes doctors, patients and appointments as one object graph in `data/snapshot.ser`. `MedicalEntity` and `Appointment` implement `Serializable` and have a `serialVersionUID`.
- **Links survive.** Serialization writes each object once, so after loading, an appointment's patient is the same object as the one in the patient list. CSV rebuilds the links from ids instead.
- **Field types.** Collection fields are declared `ArrayList`, not `List`, so the field type itself is `Serializable`.
- **Safety.** Reading a serialized file can run code from the classes it names. The loader sets an `ObjectInputFilter` that allows only `com.airtribe.meditrack.**`, `java.util.*`, `java.time.*` and `java.lang.*`. Everything else, such as a `java.io.File`, is rejected and reported as `InvalidDataException` with the cause attached. A test checks this, and fails if the filter is removed. The menu also says to load only files this program wrote.
- **Version changes.** If a class changes shape, an old snapshot may not load. CSV is the safer format for long-term storage.
- Loading replaces the current data. The menu asks first.




## Known limits


- Manual booking does not enforce clinic hours or working days. Only the suggestions do.
- Only PENDING and CONFIRMED appointments block a time. Completed and cancelled ones do not, for booking or for slot suggestions.
- The keyword lists are small and in English only. They cover common symptoms, not every one.
- Two appointments for one doctor less than 30 minutes apart are rejected. A patient can still have overlapping appointments with different doctors.
- A patient or doctor who has any appointment, even a cancelled one, cannot be deleted. Cancelled appointments can be purged first. Completed and confirmed ones stay, so those patients and doctors cannot be deleted. This keeps the appointment history, and it keeps saved files loadable.
- Bills are in memory only. After a restart, a completed appointment can be billed again.
- Doctor or patient IDs are not reused after deletion.

