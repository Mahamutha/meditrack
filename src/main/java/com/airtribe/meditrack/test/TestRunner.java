package com.airtribe.meditrack.test;


import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.entity.BillSummary;
import com.airtribe.meditrack.entity.BillType;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.exception.AppointmentNotFoundException;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.service.AIHelper;
import com.airtribe.meditrack.service.AppointmentEvent;
import com.airtribe.meditrack.service.AppointmentListener;
import com.airtribe.meditrack.service.AppointmentService;
import com.airtribe.meditrack.service.BillFactory;
import com.airtribe.meditrack.service.BillingService;
import com.airtribe.meditrack.service.ConsoleNotifier;
import com.airtribe.meditrack.service.DataPersistence;
import com.airtribe.meditrack.service.DoctorService;
import com.airtribe.meditrack.service.PatientService;
import com.airtribe.meditrack.service.ReminderTask;
import com.airtribe.meditrack.service.SnapshotPersistence;
import com.airtribe.meditrack.util.CSVUtil;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.IdGenerator;
import com.airtribe.meditrack.util.Validator;


import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InvalidClassException;
import java.io.OutputStream;
import java.io.ObjectOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;


/**
 * Manual test runner (no JUnit). Run with {@code java -cp out com.airtribe.meditrack.test.TestRunner}.
 * Prints PASS or FAIL for each check and exits with status 1 if any check fails.
 */
public class TestRunner {


    private static int passed = 0;
    private static int failed = 0;


    public static void main(String[] args) throws Exception {
        testValidation();
        testEncapsulationAndImmutability();
        testInheritanceAndOverriding();
        testOverloading();
        testCloning();
        testEnumsAndStatusRules();
        testBillingStrategyAndFactory();
        testServicesAndStreams();
        testAiHelper();
        testEqualityAndOrdering();
        testIterator();
        testObserver();
        testDeleteIntegrity();
        testPersistenceRoundTrip();
        testSerialization();
        testStartupAndSaveSafety();
        testIdGeneratorConcurrency();
        testConcurrentStore();


        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }


    // ---------- Validation and exceptions ----------


    private static void testValidation() {
        System.out.println("== Validation ==");
        expectThrows("blank name is rejected", InvalidDataException.class,
                () -> new Doctor(1, "   ", 40, "9999999", Specialization.CARDIOLOGY, 500));
        expectThrows("name with a comma is rejected (CSV safety)", InvalidDataException.class,
                () -> Validator.requireText("Smith, John", "name"));
        expectThrows("negative age is rejected", InvalidDataException.class,
                () -> Validator.requireAge(-1));
        expectThrows("bad phone is rejected", InvalidDataException.class,
                () -> Validator.requirePhone("abc"));
        expectThrows("negative fee is rejected", InvalidDataException.class,
                () -> Validator.requireNonNegative(-5, "fee"));
        expectThrows("an infinite fee is rejected", InvalidDataException.class,
                () -> Validator.requireNonNegative(Double.POSITIVE_INFINITY, "fee"));
        expectThrows("a NaN fee is rejected", InvalidDataException.class,
                () -> Validator.requireNonNegative(Double.NaN, "fee"));
        expectThrows("bad date text is rejected and chains the cause", InvalidDataException.class,
                () -> DateUtil.parse("2026-13-40 99:99"));
        check("a bad date chains the original parse error", () -> {
            try {
                DateUtil.parse("not a date");
                return false;
            } catch (InvalidDataException e) {
                return e.getCause() != null;
            }
        });
        check("a valid date parses", () ->
                DateUtil.parse("2026-12-01 09:30").equals(LocalDateTime.of(2026, 12, 1, 9, 30)));
        expectThrows("an impossible date (Feb 30) is rejected, not moved to Feb 28", InvalidDataException.class,
                () -> DateUtil.parse("2026-02-30 10:00"));
        expectThrows("an impossible date (Apr 31) is rejected", InvalidDataException.class,
                () -> DateUtil.parse("2026-04-31 10:00"));
        expectThrows("Feb 29 in a non-leap year is rejected", InvalidDataException.class,
                () -> DateUtil.parse("2026-02-29 09:00"));
        check("Feb 29 in a leap year is accepted", () ->
                DateUtil.parse("2028-02-29 09:00").equals(LocalDateTime.of(2028, 2, 29, 9, 0)));
        check("format and parse round-trip", () ->
                DateUtil.format(DateUtil.parse("2026-12-22 09:30")).equals("2026-12-22 09:30"));
    }


    // ---------- Encapsulation and immutability ----------


    private static void testEncapsulationAndImmutability() {
        System.out.println("== Encapsulation and immutability ==");
        Patient p = new Patient(1, "Asha", 30, "9876543210");
        check("setter validates through Validator", () -> {
            try {
                p.setAge(200);
                return false;
            } catch (InvalidDataException e) {
                return p.getAge() == 30;
            }
        });
        check("getMedicalHistory returns a copy", () -> {
            p.addHistory("Asthma");
            p.getMedicalHistory().clear();
            return p.getMedicalHistory().size() == 1;
        });
        check("BillSummary has only final fields and no setters", () -> {
            for (Field f : BillSummary.class.getDeclaredFields()) {
                if (!Modifier.isFinal(f.getModifiers())) {
                    return false;
                }
            }
            for (var m : BillSummary.class.getDeclaredMethods()) {
                if (m.getName().startsWith("set")) {
                    return false;
                }
            }
            return true;
        });
        check("Bill has only final fields", () -> {
            for (Field f : Bill.class.getDeclaredFields()) {
                if (!Modifier.isFinal(f.getModifiers()) && !Modifier.isStatic(f.getModifiers())) {
                    return false;
                }
            }
            return true;
        });
    }


    // ---------- Inheritance, polymorphism ----------


    private static void testInheritanceAndOverriding() {
        System.out.println("== Inheritance and overriding ==");
        Doctor d = new Doctor(2, "Ravi", 50, "9000000001", Specialization.DERMATOLOGY, 800);
        Patient young = new Patient(3, "Mira", 25, "9000000002");
        Patient senior = new Patient(4, "Arun", 70, "9000000003");
        check("Doctor and Patient are Persons (inheritance)", () -> d instanceof com.airtribe.meditrack.entity.Person
                && young instanceof com.airtribe.meditrack.entity.Person);
        check("role() is overridden per subclass", () -> d.role().equals("Doctor") && young.role().equals("Patient"));
        check("dynamic dispatch: Person.billType() picks the Patient override", () -> {
            com.airtribe.meditrack.entity.Person ref = senior;
            return ref.billType() == BillType.SENIOR_CITIZEN;
        });
        check("a patient below SENIOR_AGE gets STANDARD billing", () -> young.billType() == BillType.STANDARD);
        check("a Doctor inherits the default billType()", () -> d.billType() == BillType.STANDARD);
    }


    // ---------- Overloading ----------


    private static void testOverloading() {
        System.out.println("== Overloading ==");
        DataStore<Patient> store = new DataStore<>();
        PatientService service = new PatientService(store);
        Patient asha = service.add("Asha Rao", 30, "9876543210");
        service.add("Bilal Khan", 65, "9876543211");
        service.add("Asha Menon", 55, "9876543212");
        check("searchPatient(int id) finds by id", () ->
                service.searchPatient(asha.getId()).size() == 1
                        && service.searchPatient(asha.getId()).get(0) == asha);
        check("searchPatient(String) matches partial, case-insensitive names", () ->
                service.searchPatient("asha").size() == 2);
        check("searchPatient(int, int) finds an age range", () ->
                service.searchPatient(60, 70).size() == 1);
        expectThrows("a reversed age range is rejected", InvalidDataException.class,
                () -> service.searchPatient(70, 60));
        check("a blank name search finds nothing, instead of everyone", () ->
                service.searchPatient("   ").isEmpty() && service.searchPatient("").isEmpty());
    }


    // ---------- Cloning ----------


    private static void testCloning() {
        System.out.println("== Cloning (deep vs shallow) ==");
        Patient original = new Patient(5, "Deep", 40, "9000000005");
        original.addHistory("Allergy: penicillin");
        Patient copy = original.clone();
        check("clone is a different object with equal data", () ->
                copy != original && copy.getName().equals(original.getName()) && copy.getId() == original.getId());
        copy.addHistory("New note on copy only");
        check("deep copy: changing the clone's history does not change the original", () ->
                original.getMedicalHistory().size() == 1 && copy.getMedicalHistory().size() == 2);


        Doctor doctor = new Doctor(6, "Shared", 45, "9000000006", Specialization.PEDIATRICS, 300);
        Appointment appt = new Appointment(7, original, doctor, LocalDateTime.of(2026, 12, 1, 10, 0));
        Appointment appointmentCopy = appt.clone();
        check("Appointment clone gets a deep copy of the patient", () ->
                appointmentCopy.getPatient() != appt.getPatient());
        check("Appointment clone shares the doctor (doctors are shared resources)", () ->
                appointmentCopy.getDoctor() == appt.getDoctor());
        appointmentCopy.getPatient().addHistory("Only on the appointment copy");
        check("changing the cloned patient does not change the original appointment's patient", () ->
                appt.getPatient().getMedicalHistory().size() == 1);
    }


    // ---------- Enums and state rules ----------


    private static void testEnumsAndStatusRules() {
        System.out.println("== Enums and status rules ==");
        Doctor d = new Doctor(8, "Enum", 40, "9000000008", Specialization.ORTHOPEDICS, 600);
        Patient p = new Patient(9, "State", 30, "9000000009");
        Appointment a = new Appointment(10, p, d, LocalDateTime.of(2026, 12, 2, 9, 0));
        check("a new appointment is PENDING", () -> a.getStatus() == AppointmentStatus.PENDING);
        a.confirm();
        a.complete();
        check("CONFIRMED -> COMPLETED is allowed", () -> a.getStatus() == AppointmentStatus.COMPLETED);
        expectThrows("a COMPLETED appointment cannot be cancelled", InvalidDataException.class, a::cancel);
        check("Specialization carries a display name", () -> Specialization.CARDIOLOGY.getDisplayName().equals("Cardiology"));
    }


    // ---------- Billing strategy and factory ----------


    private static void testBillingStrategyAndFactory() {
        System.out.println("== Billing (Strategy and Factory) ==");
        Doctor d = new Doctor(11, "Bill", 40, "9000000011", Specialization.GENERAL_PHYSICIAN, 1000);
        Patient senior = new Patient(12, "Old", 80, "9000000012");
        Appointment a = new Appointment(13, senior, d, LocalDateTime.of(2026, 12, 3, 9, 0));
        Bill bill = BillFactory.forAppointment(senior, a);
        check("Factory picks SENIOR_CITIZEN for an 80-year-old", () -> bill.getBillType() == BillType.SENIOR_CITIZEN);
        check("senior discount is applied before tax", () -> Math.abs(bill.baseAmount() - 900.0) < 0.001);
        check("total = base + 18% tax", () -> Math.abs(bill.totalAmount() - 900.0 * 1.18) < 0.001);
        check("BillSummary records the discount", () -> Math.abs(bill.summary().getDiscount() - 100.0) < 0.001);
        check("INSURANCE strategy: patient pays 20%", () ->
                Math.abs(BillFactory.create(BillType.INSURANCE, senior, a).baseAmount() - 200.0) < 0.001);
        check("static config was initialized by the static block", () -> Constants.TAX_RATE == 0.18);
    }


    // ---------- Services and streams ----------


    private static void testServicesAndStreams() {
        System.out.println("== Services and streams ==");
        DataStore<Doctor> doctors = new DataStore<>();
        DataStore<Patient> patients = new DataStore<>();
        DataStore<Appointment> appointments = new DataStore<>();
        DataStore<Bill> bills = new DataStore<>();
        DoctorService ds = new DoctorService(doctors);
        PatientService ps = new PatientService(patients);
        AppointmentService as = new AppointmentService(appointments, ps, ds);
        BillingService bs = new BillingService(bills, as);


        Doctor cardio = ds.add("Heart", 50, "9100000001", Specialization.CARDIOLOGY, 1000);
        Doctor derm = ds.add("Skin", 45, "9100000002", Specialization.DERMATOLOGY, 600);
        Patient pat = ps.add("Patient Zero", 30, "9100000003");


        check("findBySpecialization filters with a stream predicate", () ->
                ds.findBySpecialization(Specialization.CARDIOLOGY).size() == 1);
        check("averageFee uses a stream average", () -> Math.abs(ds.averageFee().getAsDouble() - 800.0) < 0.001);


        Appointment a1 = as.book(pat.getId(), cardio.getId(), LocalDateTime.of(2026, 12, 5, 10, 0));
        Appointment a2 = as.book(pat.getId(), derm.getId(), LocalDateTime.of(2026, 12, 5, 11, 0));
        expectThrows("a doctor cannot be double-booked at the same time", InvalidDataException.class,
                () -> as.book(pat.getId(), cardio.getId(), LocalDateTime.of(2026, 12, 5, 10, 0)));
        check("appointmentsPerDoctor uses groupingBy and counting", () ->
                as.appointmentsPerDoctor().get("Heart") == 1L);
        expectThrows("an unknown appointment id gives AppointmentNotFoundException", AppointmentNotFoundException.class,
                () -> as.getOrThrow(9999));


        // Billing rule: only a COMPLETED appointment can be billed.
        expectThrows("a PENDING appointment cannot be billed", InvalidDataException.class,
                () -> bs.generateBill(a1.getId()));
        as.confirm(a1.getId());
        expectThrows("a CONFIRMED appointment cannot be billed yet", InvalidDataException.class,
                () -> bs.generateBill(a1.getId()));
        as.complete(a1.getId());
        Bill b = bs.generateBill(a1.getId());
        check("generateBill creates one bill for a completed appointment", () ->
                bs.listAll().size() == 1 && b.getAppointmentId() == a1.getId());
        expectThrows("a second bill for the same appointment is rejected", InvalidDataException.class,
                () -> bs.generateBill(a1.getId()));
        expectThrows("a billed appointment cannot be cancelled", InvalidDataException.class,
                () -> as.cancel(a1.getId()));
        check("after the refused cancel, the billed appointment is still COMPLETED and has one bill", () ->
                a1.getStatus() == AppointmentStatus.COMPLETED && bs.listAll().size() == 1);
        as.cancel(a2.getId());
        expectThrows("a cancelled appointment cannot be billed", InvalidDataException.class,
                () -> bs.generateBill(a2.getId()));
        check("cancelled appointments can no longer be cancelled again", () -> {
            try {
                as.cancel(a2.getId());
                return false;
            } catch (InvalidDataException e) {
                return true;
            }
        });
        check("totalRevenue sums totals with tax", () -> bs.totalRevenue() > 0);


        expectThrows("deleting an unknown patient is rejected", InvalidDataException.class, () -> ps.remove(9999));
    }


    // ---------- AI helper (rule-based) ----------


    private static void testAiHelper() {
        System.out.println("== AI helper (rule-based) ==");
        check("chest pain recommends Cardiology first", () ->
                AIHelper.recommendSpecializations("I have chest pain and palpitations").get(0) == Specialization.CARDIOLOGY);
        check("skin symptoms recommend Dermatology, commas allowed", () ->
                AIHelper.recommendSpecializations("itchy, red rash on my skin").get(0) == Specialization.DERMATOLOGY);
        check("matching ignores case and accepts plurals", () ->
                AIHelper.recommendSpecializations("RASHES").get(0) == Specialization.DERMATOLOGY);
        check("whole words only: 'crash' does not match 'rash'", () ->
                AIHelper.recommendSpecializations("car crash").equals(List.of(Specialization.GENERAL_PHYSICIAN)));
        check("no keyword match falls back to General Physician", () ->
                AIHelper.recommendSpecializations("feeling strange").equals(List.of(Specialization.GENERAL_PHYSICIAN)));
        check("a specialist outranks General Physician on a tie", () ->
                AIHelper.recommendSpecializations("my child has a fever").get(0) == Specialization.PEDIATRICS);
        check("General Physician is always the last fallback", () -> {
            List<Specialization> ranked = AIHelper.recommendSpecializations("chest pain");
            return ranked.size() == 2 && ranked.get(1) == Specialization.GENERAL_PHYSICIAN;
        });
        expectThrows("blank symptoms are rejected", InvalidDataException.class,
                () -> AIHelper.recommendSpecializations("   "));
        expectThrows("null symptoms are rejected", InvalidDataException.class,
                () -> AIHelper.recommendSpecializations(null));
        check("'children' also suggests Pediatrics", () ->
                AIHelper.recommendSpecializations("my children have a rash").contains(Specialization.PEDIATRICS));


        Doctor cheapHeart = new Doctor(31, "Cheap Heart", 40, "9300000031", Specialization.CARDIOLOGY, 500);
        Doctor priceyHeart = new Doctor(32, "Pricey Heart", 40, "9300000032", Specialization.CARDIOLOGY, 900);
        Doctor gp = new Doctor(33, "Family GP", 40, "9300000033", Specialization.GENERAL_PHYSICIAN, 300);
        check("recommendDoctors orders by rank, then by fee", () ->
                AIHelper.recommendDoctors("chest pain", List.of(gp, priceyHeart, cheapHeart))
                        .equals(List.of(cheapHeart, priceyHeart, gp)));


        // Slots. The date is fixed, so these tests never depend on today's date.
        LocalDate monday = LocalDate.of(2026, 12, 14).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        Doctor doc = new Doctor(34, "Slot Doc", 40, "9300000034", Specialization.GENERAL_PHYSICIAN, 400);
        Patient pat = new Patient(35, "Slot Patient", 30, "9300000035");
        List<Appointment> none = new ArrayList<>();


        check("slots start at opening time and step by 30 minutes", () ->
                AIHelper.suggestSlots(none, monday.atTime(8, 0), 3)
                        .equals(List.of(monday.atTime(9, 0), monday.atTime(9, 30), monday.atTime(10, 0))));
        check("a time inside a slot rounds up to the next slot", () ->
                AIHelper.suggestSlots(none, monday.atTime(9, 10), 1).get(0).equals(monday.atTime(9, 30)));
        check("a time exactly on a slot is kept", () ->
                AIHelper.suggestSlots(none, monday.atTime(9, 30), 1).get(0).equals(monday.atTime(9, 30)));


        Appointment at9 = new Appointment(36, pat, doc, monday.atTime(9, 0));
        check("a booked slot is skipped", () ->
                AIHelper.suggestSlots(List.of(at9), monday.atTime(9, 0), 1).get(0).equals(monday.atTime(9, 30)));
        Appointment at915 = new Appointment(37, pat, doc, monday.atTime(9, 15));
        check("a 09:15 booking blocks both the 09:00 and 09:30 slots", () ->
                AIHelper.suggestSlots(List.of(at915), monday.atTime(9, 0), 1).get(0).equals(monday.atTime(10, 0)));
        Appointment cancelled = new Appointment(38, pat, doc, monday.atTime(9, 0));
        cancelled.cancel();
        check("cancelled appointments do not block a slot", () ->
                AIHelper.suggestSlots(List.of(cancelled), monday.atTime(9, 0), 1).get(0).equals(monday.atTime(9, 0)));
        check("after the last slot, suggestions move to the next working day", () ->
                AIHelper.suggestSlots(none, monday.atTime(16, 45), 1).get(0).equals(monday.plusDays(1).atTime(9, 0)));
        check("the last slot of the day starts 30 minutes before closing", () ->
                AIHelper.suggestSlots(none, monday.atTime(16, 30), 1).get(0).equals(monday.atTime(16, 30)));
        check("weekends are skipped", () ->
                AIHelper.suggestSlots(none, monday.plusDays(4).atTime(16, 45), 1).get(0)
                        .equals(monday.plusDays(7).atTime(9, 0)));
        check("no suggested slot overlaps an existing appointment", () -> {
            for (LocalDateTime slot : AIHelper.suggestSlots(List.of(at915), monday.atTime(8, 0), 10)) {
                if (DateUtil.overlaps(slot, at915.getDateTime(), Constants.SLOT_MINUTES)) {
                    return false;
                }
            }
            return true;
        });
        expectThrows("count 0 is rejected", InvalidDataException.class,
                () -> AIHelper.suggestSlots(none, monday.atTime(8, 0), 0));
        expectThrows("count above the maximum is rejected", InvalidDataException.class,
                () -> AIHelper.suggestSlots(none, monday.atTime(8, 0), Constants.MAX_SLOT_SUGGESTIONS + 1));


        // Booking uses the same overlap rule as the suggestions.
        DataStore<Doctor> doctors = new DataStore<>();
        DataStore<Patient> patients = new DataStore<>();
        DataStore<Appointment> appointments = new DataStore<>();
        DoctorService ds = new DoctorService(doctors);
        PatientService ps = new PatientService(patients);
        AppointmentService as = new AppointmentService(appointments, ps, ds);
        Doctor realDoc = ds.add("Booked Doc", 45, "9300000036", Specialization.GENERAL_PHYSICIAN, 400);
        Patient realPat = ps.add("Booked Patient", 30, "9300000037");
        as.book(realPat.getId(), realDoc.getId(), monday.atTime(9, 0));
        expectThrows("booking 15 minutes after another appointment is rejected", InvalidDataException.class,
                () -> as.book(realPat.getId(), realDoc.getId(), monday.atTime(9, 15)));
        check("booking exactly 30 minutes later is allowed (back to back)", () -> {
            as.book(realPat.getId(), realDoc.getId(), monday.atTime(9, 30));
            return as.listAll().size() == 2;
        });
        check("suggestSlots through the service skips both booked slots", () ->
                as.suggestSlots(realDoc.getId(), monday.atTime(8, 0), 2)
                        .equals(List.of(monday.atTime(10, 0), monday.atTime(10, 30))));
        expectThrows("suggestSlots for an unknown doctor is rejected", InvalidDataException.class,
                () -> as.suggestSlots(9999, monday.atTime(8, 0), 1));
        check("recommend through DoctorService returns the matching specialist", () ->
                ds.recommend("tired with a cough").get(0) == realDoc);
    }


    // ---------- equals, hashCode, Comparable, Comparator, constructor chaining ----------


    private static void testEqualityAndOrdering() {
        System.out.println("== equals, hashCode, Comparable, Comparator, this(...) ==");
        Patient a = new Patient(51, "Eq One", 30, "9400000051");
        Patient b = new Patient(51, "Different Name", 40, "9400000052");
        Doctor sameIdDoctor = new Doctor(51, "Eq Doc", 40, "9400000053", Specialization.CARDIOLOGY, 100);
        check("entities with the same class and id are equal", () -> a.equals(b));
        check("equal entities have equal hash codes", () -> a.hashCode() == b.hashCode());
        check("same id but a different class is not equal", () -> !a.equals(sameIdDoctor));
        check("equals handles null and other types", () -> !a.equals(null) && !a.equals("a string"));
        check("a patient with a different id is not equal", () ->
                !a.equals(new Patient(52, "Eq One", 30, "9400000051")));
        check("a HashSet keeps one of two equal patients", () -> new HashSet<>(List.of(a, b)).size() == 1);
        check("a clone is equal to its original", () -> a.clone().equals(a));


        // Comparators on doctors and patients
        DataStore<Doctor> doctorStore = new DataStore<>();
        DoctorService ds = new DoctorService(doctorStore);
        ds.add("Zed", 40, "9400000054", Specialization.CARDIOLOGY, 300);
        ds.add("alpha", 40, "9400000055", Specialization.CARDIOLOGY, 900);
        ds.add("Mid", 40, "9400000056", Specialization.CARDIOLOGY, 600);
        check("doctors sort by fee with a Comparator", () -> names(ds.listAll(DoctorService.BY_FEE)).equals("Zed,Mid,alpha"));
        check("doctors sort by name, ignoring case", () -> names(ds.listAll(DoctorService.BY_NAME)).equals("alpha,Mid,Zed"));


        DataStore<Patient> patientStore = new DataStore<>();
        PatientService ps = new PatientService(patientStore);
        ps.add("Bob", 40, "9400000057");
        ps.add("alice", 40, "9400000058");
        ps.add("Carl", 20, "9400000059");
        check("patients sort by age, then by name", () -> names(ps.listAll(PatientService.BY_AGE)).equals("Carl,alice,Bob"));
        check("patients sort by name, ignoring case", () -> names(ps.listAll(PatientService.BY_NAME)).equals("alice,Bob,Carl"));


        // Casting: average age needs a double division
        DataStore<Patient> agesStore = new DataStore<>();
        PatientService agesService = new PatientService(agesStore);
        agesService.add("Age One", 1, "9400000064");
        agesService.add("Age Two", 2, "9400000065");
        check("average age is 1.5, not 1 (the cast avoids integer division)", () ->
                Math.abs(agesService.averageAge().getAsDouble() - 1.5) < 1e-9);
        check("average age of no patients is empty", () ->
                !new PatientService(new DataStore<>()).averageAge().isPresent());


        // Comparable on appointments
        Doctor doc = new Doctor(57, "Order Doc", 40, "9400000060", Specialization.GENERAL_PHYSICIAN, 100);
        Patient pat = new Patient(58, "Order Patient", 30, "9400000061");
        LocalDateTime nine = LocalDateTime.of(2026, 12, 14, 9, 0);
        Appointment late = new Appointment(3, pat, doc, nine.plusHours(1));
        Appointment earlyHighId = new Appointment(9, pat, doc, nine);
        Appointment earlyLowId = new Appointment(4, pat, doc, nine);
        List<Appointment> sorted = new ArrayList<>(List.of(late, earlyHighId, earlyLowId));
        Collections.sort(sorted);
        check("appointments sort by time, then by id (Comparable)", () ->
                sorted.get(0) == earlyLowId && sorted.get(1) == earlyHighId && sorted.get(2) == late);
        check("appointments with the same id are equal", () ->
                new Appointment(60, pat, doc, nine).equals(new Appointment(60, pat, doc, nine.plusDays(1))));
        check("an appointment clone equals the original", () -> late.clone().equals(late));


        DataStore<Appointment> appointmentStore = new DataStore<>();
        AppointmentService as = new AppointmentService(appointmentStore, ps, ds);
        int patientId = ps.listAll().get(0).getId();
        int doctorId = ds.listAll().get(0).getId();
        Appointment tenOClock = as.book(patientId, doctorId, nine.plusHours(1));
        Appointment nineOClock = as.book(patientId, doctorId, nine);
        check("listAll keeps booking order", () -> as.listAll().get(0) == tenOClock);
        check("listByTime sorts by time", () -> as.listByTime().get(0) == nineOClock);


        // Constructor chaining
        Patient chained = new Patient(61, "Chain", 30, "9400000062", List.of("a", "b"));
        check("the full constructor keeps the history", () -> chained.getMedicalHistory().equals(List.of("a", "b")));
        check("the short constructor chains to the full one with an empty history", () ->
                new Patient(62, "Short", 30, "9400000063").getMedicalHistory().isEmpty());
        List<String> source = new ArrayList<>(List.of("one"));
        Patient copied = new Patient(63, "Copy", 30, "9400000066", source);
        source.add("two");
        check("the constructor copies the history list", () -> copied.getMedicalHistory().size() == 1);
        expectThrows("an invalid history note is rejected by the constructor", InvalidDataException.class,
                () -> new Patient(64, "Bad", 30, "9400000067", List.of("bad;note")));
    }


    private static String names(List<? extends com.airtribe.meditrack.entity.MedicalEntity> list) {
        StringBuilder sb = new StringBuilder();
        for (com.airtribe.meditrack.entity.MedicalEntity e : list) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(e.getName());
        }
        return sb.toString();
    }


    // ---------- Iterator ----------


    private static void testIterator() {
        System.out.println("== Iterator ==");
        DataStore<Patient> store = new DataStore<>();
        for (int i = 1; i <= 3; i++) {
            store.save(new Patient(70 + i, "Iter " + i, 20 + i, "94000000" + (70 + i)));
        }
        check("a DataStore works in a for-each loop", () -> {
            int sum = 0;
            for (Patient p : store) {
                sum += p.getId();
            }
            return sum == 71 + 72 + 73;
        });
        expectThrows("Iterator.remove is blocked", UnsupportedOperationException.class, () -> {
            Iterator<Patient> it = store.iterator();
            it.next();
            it.remove();
        });
        check("changing the store inside a for-each loop does not throw", () -> {
            for (Patient p : store) {
                store.remove(p.getId());
            }
            return store.size() == 0;
        });


        DataStore<Patient> ages = new DataStore<>();
        int[] agesToAdd = {10, 20, 30, 40};
        for (int i = 0; i < agesToAdd.length; i++) {
            ages.save(new Patient(80 + i, "Age " + i, agesToAdd[i], "94000000" + (80 + i)));
        }
        check("removeIf removes the matching items with Iterator.remove and returns the count", () ->
                ages.removeIf(p -> p.getAge() >= 30) == 2 && ages.size() == 2);


        DataStore<Doctor> doctors = new DataStore<>();
        DataStore<Patient> patients = new DataStore<>();
        DoctorService ds = new DoctorService(doctors);
        PatientService ps = new PatientService(patients);
        AppointmentService as = new AppointmentService(new DataStore<>(), ps, ds);
        Doctor doc = ds.add("Purge Doc", 40, "9400000090", Specialization.GENERAL_PHYSICIAN, 100);
        Patient pat = ps.add("Purge Patient", 30, "9400000091");
        LocalDateTime nine = LocalDateTime.of(2026, 12, 14, 9, 0);
        Appointment keep = as.book(pat.getId(), doc.getId(), nine);
        Appointment drop = as.book(pat.getId(), doc.getId(), nine.plusHours(1));
        as.cancel(drop.getId());
        check("purgeCancelled removes only the cancelled appointment", () ->
                as.purgeCancelled() == 1 && as.listAll().size() == 1 && as.listAll().get(0) == keep);
    }


    // ---------- Deleting records that appointments refer to ----------


    private static void testDeleteIntegrity() throws Exception {
        System.out.println("== Deleting records that appointments refer to ==");
        DataStore<Doctor> doctors = new DataStore<>();
        DataStore<Patient> patients = new DataStore<>();
        DataStore<Appointment> appointments = new DataStore<>();
        DoctorService ds = new DoctorService(doctors);
        PatientService ps = new PatientService(patients);
        AppointmentService as = new AppointmentService(appointments, ps, ds);
        Doctor busyDoc = ds.add("Busy Doc", 40, "9700000001", Specialization.GENERAL_PHYSICIAN, 100);
        Doctor idleDoc = ds.add("Idle Doc", 40, "9700000002", Specialization.CARDIOLOGY, 100);
        Patient busyPat = ps.add("Busy Patient", 30, "9700000003");
        Patient idlePat = ps.add("Idle Patient", 30, "9700000004");
        Appointment appt = as.book(busyPat.getId(), busyDoc.getId(), LocalDateTime.of(2026, 12, 14, 9, 0));


        String patientMessage = messageOf(() -> ps.remove(busyPat.getId()));
        String doctorMessage = messageOf(() -> ds.remove(busyDoc.getId()));
        check("a patient with an appointment cannot be deleted, and the message gives the count", () ->
                patientMessage != null && patientMessage.contains("1 appointment"));
        check("a doctor with an appointment cannot be deleted, and the message gives the count", () ->
                doctorMessage != null && doctorMessage.contains("1 appointment"));
        check("the refused patient and doctor are still stored", () ->
                ps.getOrThrow(busyPat.getId()) == busyPat && ds.getOrThrow(busyDoc.getId()) == busyDoc);
        check("a patient and a doctor without appointments can be deleted", () -> {
            ps.remove(idlePat.getId());
            ds.remove(idleDoc.getId());
            return ps.searchPatient(idlePat.getId()).isEmpty() && !doctors.contains(idleDoc.getId());
        });
        expectThrows("deleting an unknown patient still says it was not found", InvalidDataException.class,
                () -> ps.remove(9999));
        expectThrows("deleting an unknown doctor still says it was not found", InvalidDataException.class,
                () -> ds.remove(9999));


        as.cancel(appt.getId());
        check("a cancelled appointment still blocks the delete", () ->
                messageOf(() -> ps.remove(busyPat.getId())) != null);
        as.purgeCancelled();
        check("after the cancelled appointment is purged, the patient and the doctor can be deleted", () -> {
            ps.remove(busyPat.getId());
            ds.remove(busyDoc.getId());
            return patients.size() == 0 && doctors.size() == 0;
        });


        // Regression: the refused delete used to leave a file that could not be loaded.
        DataStore<Doctor> doctors2 = new DataStore<>();
        DataStore<Patient> patients2 = new DataStore<>();
        DataStore<Appointment> appointments2 = new DataStore<>();
        DoctorService ds2 = new DoctorService(doctors2);
        PatientService ps2 = new PatientService(patients2);
        AppointmentService as2 = new AppointmentService(appointments2, ps2, ds2);
        Doctor doc2 = ds2.add("Saved Doc", 40, "9700000005", Specialization.PEDIATRICS, 100);
        Patient pat2 = ps2.add("Saved Patient", 30, "9700000006");
        as2.book(pat2.getId(), doc2.getId(), LocalDateTime.of(2026, 12, 15, 9, 0));
        messageOf(() -> ps2.remove(pat2.getId()));
        Path dir = Files.createTempDirectory("meditrack-delete");
        DataPersistence.save(dir, doctors2, patients2, appointments2);
        DataStore<Doctor> doctors3 = new DataStore<>();
        DataStore<Patient> patients3 = new DataStore<>();
        DataStore<Appointment> appointments3 = new DataStore<>();
        DataPersistence.load(dir, doctors3, patients3, appointments3);
        check("after a refused delete, saved data still loads with its appointment", () ->
                appointments3.size() == 1 && patients3.size() == 1 && doctors3.size() == 1);
    }


    /** Runs the action and returns the InvalidDataException message, or null if nothing was thrown. */
    private static String messageOf(Runnable action) {
        try {
            action.run();
            return null;
        } catch (InvalidDataException e) {
            return e.getMessage();
        }
    }


    // ---------- Observer, reminders ----------


    private static void testObserver() {
        System.out.println("== Observer and reminders ==");
        DataStore<Doctor> doctors = new DataStore<>();
        DataStore<Patient> patients = new DataStore<>();
        DoctorService ds = new DoctorService(doctors);
        PatientService ps = new PatientService(patients);
        AppointmentService as = new AppointmentService(new DataStore<>(), ps, ds);
        Doctor doc = ds.add("Observer Doc", 40, "9400000092", Specialization.GENERAL_PHYSICIAN, 100);
        Patient pat = ps.add("Observer Patient", 30, "9400000093");
        LocalDateTime nine = LocalDateTime.of(2026, 12, 14, 9, 0);


        List<String> events = new ArrayList<>();
        AppointmentListener recorder = (event, appointment) -> events.add(event + ":" + appointment.getId());
        as.addListener(recorder);
        Appointment first = as.book(pat.getId(), doc.getId(), nine);
        as.confirm(first.getId());
        as.complete(first.getId());
        Appointment second = as.book(pat.getId(), doc.getId(), nine.plusHours(2));
        as.cancel(second.getId());
        check("listeners are told about booked, confirmed, completed and cancelled, in order", () ->
                events.equals(List.of("BOOKED:" + first.getId(), "CONFIRMED:" + first.getId(),
                        "COMPLETED:" + first.getId(), "BOOKED:" + second.getId(), "CANCELLED:" + second.getId())));


        as.removeListener(recorder);
        as.book(pat.getId(), doc.getId(), nine.plusHours(4));
        check("a removed listener gets no more events", () -> events.size() == 5);
        expectThrows("a null listener is rejected", InvalidDataException.class, () -> as.addListener(null));


        // A failing listener must not break the booking or the other listeners.
        List<String> afterFailure = new ArrayList<>();
        as.addListener((event, appointment) -> {
            throw new IllegalStateException("boom");
        });
        as.addListener((event, appointment) -> afterFailure.add(event.name()));
        PrintStream originalErr = System.err;
        ByteArrayOutputStream errBuffer = new ByteArrayOutputStream();
        Appointment survivor;
        try {
            System.setErr(new PrintStream(errBuffer));
            survivor = as.book(pat.getId(), doc.getId(), nine.plusHours(6));
        } finally {
            System.setErr(originalErr);
        }
        check("a failing listener does not stop the booking", () -> as.getOrThrow(survivor.getId()) == survivor);
        check("listeners after a failing one still run", () -> afterFailure.equals(List.of("BOOKED")));
        check("the listener failure is reported on stderr", () -> errBuffer.toString().contains("boom"));


        // Console notifier
        ByteArrayOutputStream outBuffer = new ByteArrayOutputStream();
        new ConsoleNotifier(new PrintStream(outBuffer)).onEvent(AppointmentEvent.BOOKED, first);
        check("ConsoleNotifier prints the event and the patient name", () ->
                outBuffer.toString().contains("BOOKED") && outBuffer.toString().contains("Observer Patient"));


        // Reminders, with a fixed "now"
        DataStore<Doctor> doctors2 = new DataStore<>();
        DataStore<Patient> patients2 = new DataStore<>();
        DoctorService ds2 = new DoctorService(doctors2);
        PatientService ps2 = new PatientService(patients2);
        AppointmentService as2 = new AppointmentService(new DataStore<>(), ps2, ds2);
        Doctor doc2 = ds2.add("Reminder Doc", 40, "9400000094", Specialization.GENERAL_PHYSICIAN, 100);
        Patient pat2 = ps2.add("Reminder Patient", 30, "9400000095");
        List<String> reminders = new ArrayList<>();
        as2.addListener((event, appointment) -> {
            if (event == AppointmentEvent.REMINDER) {
                reminders.add(String.valueOf(appointment.getId()));
            }
        });
        LocalDateTime now = LocalDateTime.of(2026, 12, 14, 9, 0);
        Appointment past = as2.book(pat2.getId(), doc2.getId(), now.minusHours(1));
        Appointment soon = as2.book(pat2.getId(), doc2.getId(), now.plusMinutes(30));
        Appointment pendingSoon = as2.book(pat2.getId(), doc2.getId(), now.plusMinutes(60));
        Appointment later = as2.book(pat2.getId(), doc2.getId(), now.plusHours(3));
        as2.confirm(past.getId());
        as2.confirm(soon.getId());
        as2.confirm(later.getId());
        check("a confirmed appointment within the hour gets one reminder", () ->
                as2.sendReminders(now, 60) == 1 && reminders.equals(List.of(String.valueOf(soon.getId()))));
        check("the same appointment is not reminded twice", () -> as2.sendReminders(now, 60) == 0);
        check("pending, past and distant appointments get no reminder", () -> reminders.size() == 1);
        check("a later check reminds the appointment that is now close", () ->
                as2.sendReminders(now.plusHours(2).plusMinutes(30), 60) == 1 && reminders.size() == 2);
        check("ReminderTask.run does not throw", () -> {
            new ReminderTask(as2).run();
            return true;
        });
    }


    // ---------- CSV persistence ----------


    private static void testPersistenceRoundTrip() throws Exception {
        System.out.println("== File I/O (CSV round trip) ==");
        Path dir = Files.createTempDirectory("meditrack-test");
        DataStore<Doctor> doctors = new DataStore<>();
        DataStore<Patient> patients = new DataStore<>();
        DataStore<Appointment> appointments = new DataStore<>();
        DoctorService ds = new DoctorService(doctors);
        PatientService ps = new PatientService(patients);
        AppointmentService as = new AppointmentService(appointments, ps, ds);


        Doctor doc = ds.add("Round Trip", 41, "9200000001", Specialization.PEDIATRICS, 450);
        Patient pat = ps.add("Trip Patient", 33, "9200000002");
        pat.addHistory("Note one");
        pat.addHistory("Note two");
        Appointment appt = as.book(pat.getId(), doc.getId(), LocalDateTime.of(2026, 12, 9, 14, 30));
        as.confirm(appt.getId());


        DataPersistence.save(dir, doctors, patients, appointments);


        DataStore<Doctor> doctors2 = new DataStore<>();
        DataStore<Patient> patients2 = new DataStore<>();
        DataStore<Appointment> appointments2 = new DataStore<>();
        DataPersistence.load(dir, doctors2, patients2, appointments2);
        check("doctors survive a save and load", () -> doctors2.size() == 1
                && doctors2.findById(doc.getId()).get().getName().equals("Round Trip"));
        check("patient medical history survives a save and load", () ->
                patients2.findById(pat.getId()).get().getMedicalHistory().size() == 2);
        check("appointment status is restored through the lifecycle rules", () ->
                appointments2.findById(appt.getId()).get().getStatus() == AppointmentStatus.CONFIRMED);
        check("appointment references point to the loaded patient and doctor", () ->
                appointments2.findById(appt.getId()).get().getPatient() == patients2.findById(pat.getId()).get());


        Path bad = dir.resolve(Constants.PATIENTS_FILE);
        CSVUtil.writeLines(bad, List.of("oops,not-a-number,x,y,"));
        expectThrows("a corrupt CSV line raises InvalidDataException with the cause chained", InvalidDataException.class,
                () -> DataPersistence.load(dir, new DataStore<>(), new DataStore<>(), new DataStore<>()));


        check("CSV split keeps empty trailing fields", () -> CSVUtil.fromLine("a,,").size() == 3);
    }


    // ---------- Concurrency ----------


    private static void testIdGeneratorConcurrency() throws InterruptedException {
        System.out.println("== Concurrency (IdGenerator) ==");
        int threads = 8;
        int perThread = 2000;
        Set<Integer> ids = java.util.Collections.synchronizedSet(new HashSet<>());
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger errors = new AtomicInteger();
        List<Thread> workers = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            Thread worker = new Thread(() -> {
                try {
                    start.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                for (int i = 0; i < perThread; i++) {
                    if (!ids.add(IdGenerator.getInstance().nextId("concurrency-test"))) {
                        errors.incrementAndGet();
                    }
                }
            });
            workers.add(worker);
            worker.start();
        }
        start.countDown();
        for (Thread w : workers) {
            w.join();
        }
        check("8 threads x 2000 ids are all unique", () -> errors.get() == 0 && ids.size() == threads * perThread);
    }


    // ---------- Java serialization ----------


    private static void testSerialization() throws Exception {
        System.out.println("== Java serialization ==");
        Path dir = Files.createTempDirectory("meditrack-snapshot");
        Path file = dir.resolve("snapshot.ser");


        DataStore<Doctor> doctors = new DataStore<>();
        DataStore<Patient> patients = new DataStore<>();
        DataStore<Appointment> appointments = new DataStore<>();
        DoctorService ds = new DoctorService(doctors);
        PatientService ps = new PatientService(patients);
        AppointmentService as = new AppointmentService(appointments, ps, ds);
        Doctor doc = ds.add("Snap Doc", 41, "9600000001", Specialization.DERMATOLOGY, 700);
        Patient pat = ps.add("Snap Patient", 33, "9600000002");
        pat.addHistory("Note A");
        Appointment appt = as.book(pat.getId(), doc.getId(), LocalDateTime.of(2026, 12, 15, 11, 0));
        as.confirm(appt.getId());


        SnapshotPersistence.save(file, doctors, patients, appointments);


        DataStore<Doctor> doctors2 = new DataStore<>();
        DataStore<Patient> patients2 = new DataStore<>();
        DataStore<Appointment> appointments2 = new DataStore<>();
        doctors2.save(new Doctor(999, "Stray", 40, "9600000009", Specialization.PEDIATRICS, 1));
        SnapshotPersistence.load(file, doctors2, patients2, appointments2);


        check("a snapshot restores all three collections", () ->
                doctors2.size() == 1 && patients2.size() == 1 && appointments2.size() == 1);
        check("loading a snapshot replaces the existing data", () -> !doctors2.contains(999));
        check("doctor fields and enum survive serialization", () ->
                doctors2.findById(doc.getId()).get().getSpecialization() == Specialization.DERMATOLOGY
                        && doctors2.findById(doc.getId()).get().getConsultationFee() == 700);
        check("patient history survives serialization", () ->
                patients2.findById(pat.getId()).get().getMedicalHistory().equals(List.of("Note A")));
        check("appointment status and time survive serialization", () -> {
            Appointment loaded = appointments2.findById(appt.getId()).get();
            return loaded.getStatus() == AppointmentStatus.CONFIRMED
                    && loaded.getDateTime().equals(LocalDateTime.of(2026, 12, 15, 11, 0));
        });
        check("object links survive: the appointment's patient is the same object as in the patient list", () ->
                appointments2.findById(appt.getId()).get().getPatient() == patients2.findById(pat.getId()).get());


        expectThrows("a missing snapshot file is rejected", InvalidDataException.class,
                () -> SnapshotPersistence.load(dir.resolve("missing.ser"), new DataStore<>(), new DataStore<>(), new DataStore<>()));


        Path hostile = dir.resolve("hostile.ser");
        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(hostile))) {
            out.writeObject(new File("not-allowed"));
        }
        check("a file holding a class outside the allow-list is rejected, with the cause chained", () -> {
            try {
                SnapshotPersistence.load(hostile, new DataStore<>(), new DataStore<>(), new DataStore<>());
                return false;
            } catch (InvalidDataException e) {
                return e.getCause() instanceof InvalidClassException;
            }
        });


        Path wrongType = dir.resolve("string.ser");
        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(wrongType))) {
            out.writeObject("just a string");
        }
        expectThrows("an allowed class that is not a snapshot is rejected", InvalidDataException.class,
                () -> SnapshotPersistence.load(wrongType, new DataStore<>(), new DataStore<>(), new DataStore<>()));


        Path garbage = dir.resolve("garbage.ser");
        Files.write(garbage, new byte[]{1, 2, 3, 4, 5});
        expectThrows("a corrupt file is rejected", InvalidDataException.class,
                () -> SnapshotPersistence.load(garbage, new DataStore<>(), new DataStore<>(), new DataStore<>()));
    }


    // ---------- Startup and save safety (runs the real Main in a child process) ----------


    private static void testStartupAndSaveSafety() throws Exception {
        System.out.println("== Startup and save safety (real Main in a child process) ==");
        Path emptyDir = Files.createTempDirectory("meditrack-empty");
        check("hasSavedFiles is false when no CSV file exists", () -> !DataPersistence.hasSavedFiles(emptyDir));


        // 1) A corrupt CSV at startup
        Path work = Files.createTempDirectory("meditrack-startup");
        Path data = Files.createDirectories(work.resolve(Constants.DATA_DIR));
        CSVUtil.writeLines(data.resolve(Constants.PATIENTS_FILE), List.of("oops,not-a-number,x,y,"));
        ProcessResult bad = runMain(work, "", "--loadData");
        check("a corrupt CSV at startup exits with status 1", () -> bad.exitCode == 1);
        check("the startup error names the bad line, and no stack trace is printed", () ->
                bad.output.contains("Could not load data") && bad.output.contains("bad patient line")
                        && !bad.output.contains("\tat com.airtribe"));
        check("hasSavedFiles is true once a CSV file exists", () -> DataPersistence.hasSavedFiles(data));


        // 2) Saving without loading must ask before replacing existing files
        Path work2 = Files.createTempDirectory("meditrack-overwrite");
        Path data2 = Files.createDirectories(work2.resolve(Constants.DATA_DIR));
        Path patients2 = data2.resolve(Constants.PATIENTS_FILE);
        List<String> original = List.of("1,Keep Me,40,9800000001,");
        CSVUtil.writeLines(patients2, original);
        // Menu input: 5 = save, n = decline, 0 = exit, n = do not save on exit
        ProcessResult declined = runMain(work2, "5\nn\n0\nn\n");
        check("saving over existing files asks first, and 'n' leaves the files unchanged", () ->
                declined.output.contains("Save cancelled") && CSVUtil.readLines(patients2).equals(original));


        ProcessResult accepted = runMain(work2, "5\ny\n0\nn\n");
        check("answering 'y' replaces the files with the data in memory", () ->
                accepted.output.contains("Saved to") && CSVUtil.readLines(patients2).isEmpty());


        // 3) After --loadData the memory matches the files, so there is nothing to protect
        ProcessResult loadedThenSaved = runMain(work2, "5\n0\nn\n", "--loadData");
        check("after --loadData, saving does not ask", () ->
                loadedThenSaved.output.contains("Saved to") && !loadedThenSaved.output.contains("Continue?"));


        // 4) Loading a snapshot replaces the data, so old bills must not survive it.
        //    Menu input: add a doctor, add a patient, book, confirm, complete, bill, show revenue,
        //    save a snapshot, load it, show revenue again, then exit.
        Path work3 = Files.createTempDirectory("meditrack-snapshot-bills");
        String input = String.join("\n",
                "1", "1", "Dr Test", "45", "9876500001", "1", "800",
                "2", "1", "Pat Test", "30", "9876500002",
                "3", "1", "1", "1", "2026-12-22 09:00",
                "3", "3", "1",
                "3", "5", "1",
                "4", "1", "1",
                "4", "3",
                "7", "1",
                "7", "2", "y",
                "4", "3",
                "0", "n") + "\n";
        ProcessResult flow = runMain(work3, input);
        int before = flow.output.indexOf("Total revenue incl. tax: 944.00");
        int loaded = flow.output.indexOf("Loaded 1 doctor(s)");
        int after = flow.output.lastIndexOf("Total revenue incl. tax: 0.00");
        check("before the snapshot load, the bill counts in the revenue (944.00)", () -> before >= 0);
        check("after loading a snapshot, the old bill is gone (revenue 0.00)", () -> loaded > before && after > loaded);
    }


    private static final class ProcessResult {
        private final int exitCode;
        private final String output;


        private ProcessResult(int exitCode, String output) {
            this.exitCode = exitCode;
            this.output = output;
        }
    }


    /** Starts the real Main in a new JVM inside workDir, feeds it the given input, and returns its exit code and output. */
    private static ProcessResult runMain(Path workDir, String stdin, String... args) throws Exception {
        String java = Paths.get(System.getProperty("java.home"), "bin", "java").toString();
        StringBuilder classPath = new StringBuilder();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            if (classPath.length() > 0) {
                classPath.append(File.pathSeparator);
            }
            classPath.append(Paths.get(entry).toAbsolutePath());   // the child runs in another folder
        }
        List<String> command = new ArrayList<>(List.of(java, "-cp", classPath.toString(), "com.airtribe.meditrack.Main"));
        command.addAll(List.of(args));
        Path outputFile = Files.createTempFile("meditrack-child", ".txt");
        Process process = new ProcessBuilder(command)
                .directory(workDir.toFile())
                .redirectErrorStream(true)
                .redirectOutput(outputFile.toFile())
                .start();
        try (OutputStream in = process.getOutputStream()) {
            in.write(stdin.getBytes(StandardCharsets.UTF_8));
        }
        // Wait with a limit, so a stuck child can never hang the test run.
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IllegalStateException("Main did not finish within 30 seconds");
        }
        return new ProcessResult(process.exitValue(), new String(Files.readAllBytes(outputFile), StandardCharsets.UTF_8));
    }


    // ---------- Concurrency: synchronized store ----------


    private static void testConcurrentStore() throws InterruptedException {
        System.out.println("== Concurrency (synchronized DataStore) ==");
        DataStore<Patient> store = new DataStore<>();
        int writers = 8;
        int perWriter = 500;
        AtomicInteger errors = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>();
        for (int w = 0; w < writers; w++) {
            int base = w * 1000;
            Thread writer = new Thread(() -> {
                try {
                    start.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                for (int i = 1; i <= perWriter; i++) {
                    int id = base + i;
                    store.save(new Patient(id, "Con " + id, 30, "9500000000"));
                }
            });
            threads.add(writer);
            writer.start();
        }
        Thread reader = new Thread(() -> {
            try {
                start.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            for (int i = 0; i < 300; i++) {
                try {
                    store.findAll().size();
                    for (Patient p : store) {
                        p.getId();
                    }
                } catch (RuntimeException e) {
                    errors.incrementAndGet();
                }
            }
        });
        threads.add(reader);
        reader.start();
        start.countDown();
        for (Thread t : threads) {
            t.join();
        }
        check("8 writers x 500 saves while a reader loops: no lost items, no exceptions", () ->
                errors.get() == 0 && store.size() == writers * perWriter);
    }


    // ---------- Helpers ----------


    private static void check(String name, Supplier<Boolean> test) {
        boolean ok;
        try {
            ok = test.get();
        } catch (RuntimeException e) {
            ok = false;
            System.out.println("   exception: " + e);
        }
        report(name, ok);
    }


    private static void expectThrows(String name, Class<? extends RuntimeException> type, Runnable action) {
        boolean ok;
        try {
            action.run();
            ok = false;
        } catch (RuntimeException e) {
            ok = type.isInstance(e);
            if (!ok) {
                System.out.println("   got " + e);
            }
        }
        report(name, ok);
    }


    private static void report(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("  PASS  " + name);
        } else {
            failed++;
            System.out.println("  FAIL  " + name);
        }
    }
}
