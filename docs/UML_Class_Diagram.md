# UML Class Diagrams

These diagrams are written in [Mermaid](https://mermaid.js.org). GitHub shows them as pictures when you open
this file. To view them elsewhere, paste a code block into https://mermaid.live.

The diagrams are split in three so each one stays readable. They show the main fields and methods, not every one.

**How to read the arrows**

| Arrow | Meaning |
|---|---|
| `A <\|-- B` | B extends A (inheritance) |
| `A <\|.. B` | B implements interface A |
| `A --> B` | A holds a reference to B |
| `A ..> B` | A uses or creates B |
| `A o-- B` | A keeps a collection of B |

## 1. Entity model (inheritance, interfaces, enums)

```mermaid
classDiagram
    direction TB

    class Identifiable {
        <<interface>>
        +getId() int
    }
    class Searchable {
        <<interface>>
        +matches(String keyword) boolean
        +searchLabel() String
    }
    class Payable {
        <<interface>>
        +baseAmount() double
        +taxAmount() double
        +totalAmount() double
    }
    class BillingStrategy {
        <<interface>>
        +apply(double consultationFee) double
    }

    class MedicalEntity {
        <<abstract>>
        -int id
        -String name
        +role() String
        +equals(Object) boolean
        +hashCode() int
    }
    class Person {
        <<abstract>>
        -int age
        -String phone
        +billType() BillType
    }
    class Doctor {
        -double consultationFee
        +role() String
    }
    class Patient {
        -ArrayList~String~ medicalHistory
        +Patient(id, name, age, phone)
        +Patient(id, name, age, phone, history)
        +role() String
        +billType() BillType
        +clone() Patient
    }
    class Appointment {
        -int id
        -LocalDateTime dateTime
        +confirm()
        +cancel()
        +complete()
        +clone() Appointment
        +compareTo(Appointment) int
    }
    class Bill {
        <<immutable>>
        -int id
        -double consultationFee
        +summary() BillSummary
    }
    class BillSummary {
        <<immutable>>
        -int billId
        -double total
    }

    class Specialization {
        <<enumeration>>
        GENERAL_PHYSICIAN
        CARDIOLOGY
        DERMATOLOGY
        PEDIATRICS
        ORTHOPEDICS
    }
    class AppointmentStatus {
        <<enumeration>>
        PENDING
        CONFIRMED
        CANCELLED
        COMPLETED
        +canMoveTo(AppointmentStatus) boolean
    }
    class BillType {
        <<enumeration>>
        STANDARD
        SENIOR_CITIZEN
        INSURANCE
    }

    Identifiable <|.. MedicalEntity
    Searchable <|.. MedicalEntity
    MedicalEntity <|-- Person
    Person <|-- Doctor
    Person <|-- Patient

    Identifiable <|.. Appointment
    Identifiable <|.. Bill
    Payable <|.. Bill
    BillingStrategy <|.. BillType

    Doctor --> Specialization
    Appointment --> Patient : deep copy on clone
    Appointment --> Doctor : shared on clone
    Appointment --> AppointmentStatus
    Bill --> BillType
    Bill ..> BillSummary : creates
    Person ..> BillType : billType()
```

`Patient` overrides `Person.billType()` to return `SENIOR_CITIZEN` for age 60 and over. `Appointment.clone()` copies the patient (deep copy) and keeps the same doctor (shared).

## 2. Services, storage and patterns

```mermaid
classDiagram
    direction LR

    class Main {
        +main(String[] args)
    }

    class DataStore~T~ {
        -Map~Integer, T~ items
        +save(T)
        +findById(int) Optional~T~
        +findAll() List~T~
        +removeIf(Predicate) int
        +iterator() Iterator~T~
    }
    class Iterable~T~ {
        <<interface>>
    }

    class DoctorService {
        +add(...) Doctor
        +findBySpecialization(Specialization) List
        +averageFee() OptionalDouble
        +recommend(String symptoms) List
        +addRemovalCheck(IntUnaryOperator)
        +remove(int id)
    }
    class PatientService {
        +add(...) Patient
        +searchPatient(int id) List
        +searchPatient(String name) List
        +searchPatient(int minAge, int maxAge) List
        +averageAge() OptionalDouble
        +addRemovalCheck(IntUnaryOperator)
        +remove(int id)
    }
    class AppointmentService {
        +book(patientId, doctorId, time) Appointment
        +confirm(int)
        +cancel(int)
        +complete(int)
        +suggestSlots(doctorId, from, count) List
        +sendReminders(now, minutes) int
        +addListener(AppointmentListener)
    }
    class BillingService {
        +generateBill(int appointmentId) Bill
        +totalRevenue() double
    }
    class BillFactory {
        <<factory>>
        +forAppointment(Patient, Appointment) Bill
        +create(BillType, Patient, Appointment) Bill
    }
    class AIHelper {
        <<rule_based>>
        +recommendSpecializations(String) List
        +suggestSlots(List, from, count) List
    }
    class IdGenerator {
        <<singleton>>
        -IdGenerator()
        +getInstance() IdGenerator
        +nextId(String kind) int
    }
    class Validator {
        <<utility>>
    }

    class AppointmentListener {
        <<interface>>
        +onEvent(AppointmentEvent, Appointment)
    }
    class ConsoleNotifier {
        +onEvent(AppointmentEvent, Appointment)
    }
    class AppointmentEvent {
        <<enumeration>>
        BOOKED
        CONFIRMED
        CANCELLED
        COMPLETED
        REMINDER
    }
    class ReminderTask {
        +run()
    }
    class TimerTask {
        <<java_util>>
    }

    Main --> DoctorService
    Main --> PatientService
    Main --> AppointmentService
    Main --> BillingService
    Main ..> ReminderTask : with --reminders

    Iterable <|.. DataStore
    DoctorService --> DataStore
    PatientService --> DataStore
    AppointmentService --> DataStore
    BillingService --> DataStore

    AppointmentService --> DoctorService : registers a removal check
    AppointmentService --> PatientService : registers a removal check
    BillingService --> AppointmentService
    BillingService ..> BillFactory : creates bills
    DoctorService ..> AIHelper
    AppointmentService ..> AIHelper

    DoctorService ..> IdGenerator
    PatientService ..> IdGenerator
    AppointmentService ..> IdGenerator
    BillFactory ..> IdGenerator

    AppointmentService o-- AppointmentListener : notifies
    AppointmentListener <|.. ConsoleNotifier
    AppointmentListener ..> AppointmentEvent
    TimerTask <|-- ReminderTask
    ReminderTask --> AppointmentService : sendReminders
```

Patterns in this diagram: **Singleton** (`IdGenerator`), **Factory** (`BillFactory`), **Observer** (`AppointmentService` and `AppointmentListener`), and **Strategy** (`BillType`, in diagram 1). Every service takes its `DataStore` in its constructor. All services use `Validator` through the entities, so those arrows are left out.

## 3. Persistence (Template Method and serialization)

```mermaid
classDiagram
    direction TB

    class CsvTable~T~ {
        <<abstract>>
        -String label
        -DataStore~T~ store
        +load(Path) int
        +save(Path)
        #parse(List fields) T
        #toFields(T item) String[]
    }
    class DoctorTable {
        #parse(List fields) Doctor
        #toFields(Doctor) String[]
    }
    class PatientTable {
        #parse(List fields) Patient
        #toFields(Patient) String[]
    }
    class AppointmentTable {
        #parse(List fields) Appointment
        #toFields(Appointment) String[]
    }
    class DataPersistence {
        +save(Path, doctors, patients, appointments)
        +load(Path, doctors, patients, appointments)
    }
    class SnapshotPersistence {
        <<serialization>>
        -ObjectInputFilter ALLOW_LIST
        +save(Path, doctors, patients, appointments)
        +load(Path, doctors, patients, appointments)
    }
    class CSVUtil {
        <<utility>>
        +readLines(Path) List
        +writeLines(Path, List)
        +toLine(String[] fields) String
        +fromLine(String) List
    }
    class DataStore~T~

    CsvTable <|-- DoctorTable
    CsvTable <|-- PatientTable
    CsvTable <|-- AppointmentTable
    DataPersistence ..> DoctorTable : nested class
    DataPersistence ..> PatientTable : nested class
    DataPersistence ..> AppointmentTable : nested class
    CsvTable --> DataStore
    CsvTable ..> CSVUtil
    SnapshotPersistence --> DataStore
```

**Template Method:** `CsvTable.load` and `CsvTable.save` fix the steps. The three table classes fill in only `parse` and `toFields`. `CsvTable` is package-private, and the three table classes are private nested classes of `DataPersistence`.

**Snapshot:** `SnapshotPersistence` writes the whole object graph with Java serialization and reads it back through an allow-list filter.

## Exceptions

```mermaid
classDiagram
    direction LR
    class RuntimeException {
        <<java_lang>>
    }
    class InvalidDataException {
        +InvalidDataException(String)
        +InvalidDataException(String, Throwable cause)
    }
    class AppointmentNotFoundException {
        +AppointmentNotFoundException(int id)
    }
    RuntimeException <|-- InvalidDataException
    RuntimeException <|-- AppointmentNotFoundException
```
