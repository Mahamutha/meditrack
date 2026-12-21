package com.airtribe.meditrack.service;


import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.exception.AppointmentNotFoundException;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.IdGenerator;
import com.airtribe.meditrack.util.Validator;


import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;


/**
 * Appointment business rules. This class is the subject of the Observer pattern: it tells the
 * registered AppointmentListeners about every booking, status change and reminder.
 */
public class AppointmentService {


    private final DataStore<Appointment> appointments;
    private final PatientService patientService;
    private final DoctorService doctorService;


    // CopyOnWriteArrayList: safe to loop over while another thread adds or removes a listener.
    private final List<AppointmentListener> listeners = new CopyOnWriteArrayList<>();
    // ids that already got a reminder. A concurrent set, because the timer thread and the menu thread both use it.
    private final Set<Integer> reminded = ConcurrentHashMap.newKeySet();


    public AppointmentService(DataStore<Appointment> appointments,
                              PatientService patientService, DoctorService doctorService) {
        this.appointments = appointments;
        this.patientService = patientService;
        this.doctorService = doctorService;
        // A patient or doctor with appointments must not be deleted, or the appointments would point to nothing
        // (and a saved file could no longer be loaded).
        patientService.addRemovalCheck(id -> appointments.findAll(a -> a.getPatient().getId() == id).size());
        doctorService.addRemovalCheck(id -> appointments.findAll(a -> a.getDoctor().getId() == id).size());
    }


    // ---------- Observer ----------


    public void addListener(AppointmentListener listener) {
        listeners.add(Validator.requireNonNull(listener, "listener"));
    }


    public void removeListener(AppointmentListener listener) {
        listeners.remove(listener);
    }


    /** One failing listener must not stop the operation or the other listeners. */
    private void notifyListeners(AppointmentEvent event, Appointment appointment) {
        for (AppointmentListener listener : listeners) {
            try {
                listener.onEvent(event, appointment);
            } catch (RuntimeException e) {
                System.err.println("Listener failed on " + event + " for appointment #"
                        + appointment.getId() + ": " + e.getMessage());
            }
        }
    }


    /**
     * Sends a REMINDER for each CONFIRMED appointment that starts between {@code now} and
     * {@code now + withinMinutes}, once per appointment. Returns how many reminders were sent.
     */
    public int sendReminders(LocalDateTime now, int withinMinutes) {
        LocalDateTime limit = now.plusMinutes(withinMinutes);
        int sent = 0;
        for (Appointment a : appointments) {
            boolean due = a.getStatus() == AppointmentStatus.CONFIRMED
                    && !a.getDateTime().isBefore(now)
                    && !a.getDateTime().isAfter(limit);
            // add() returns false if the id was already there, so each appointment is reminded once.
            if (due && reminded.add(a.getId())) {
                notifyListeners(AppointmentEvent.REMINDER, a);
                sent++;
            }
        }
        return sent;
    }


    /** Forget which appointments were already reminded. Needed after the appointments are replaced. */
    public void resetReminders() {
        reminded.clear();
    }


    // ---------- Booking and status ----------


    public Appointment book(int patientId, int doctorId, LocalDateTime dateTime) {
        Patient patient = patientService.getOrThrow(patientId);
        Doctor doctor = doctorService.getOrThrow(doctorId);
        boolean doctorBusy = appointments.findAll(a -> a.getDoctor().getId() == doctorId
                        && DateUtil.overlaps(a.getDateTime(), dateTime, Constants.SLOT_MINUTES)
                        && isActive(a.getStatus()))
                .size() > 0;
        if (doctorBusy) {
            throw new InvalidDataException("Dr. " + doctor.getName() + " already has an appointment within "
                    + Constants.SLOT_MINUTES + " minutes of " + dateTime);
        }
        Appointment appointment = new Appointment(IdGenerator.getInstance().nextId("appointment"),
                patient, doctor, dateTime);
        appointments.save(appointment);
        notifyListeners(AppointmentEvent.BOOKED, appointment);
        return appointment;
    }


    /** Free slots for a doctor from the given time. The time is a parameter so tests do not depend on the clock. */
    public List<LocalDateTime> suggestSlots(int doctorId, LocalDateTime from, int count) {
        doctorService.getOrThrow(doctorId);
        List<Appointment> doctorAppointments = appointments.findAll(a -> a.getDoctor().getId() == doctorId);
        return AIHelper.suggestSlots(doctorAppointments, from, count);
    }


    public Appointment getOrThrow(int id) {
        return appointments.findById(id).orElseThrow(() -> new AppointmentNotFoundException(id));
    }


    public void confirm(int id) {
        Appointment appointment = getOrThrow(id);
        appointment.confirm();
        notifyListeners(AppointmentEvent.CONFIRMED, appointment);
    }


    public void cancel(int id) {
        Appointment appointment = getOrThrow(id);
        appointment.cancel();
        notifyListeners(AppointmentEvent.CANCELLED, appointment);
    }


    public void complete(int id) {
        Appointment appointment = getOrThrow(id);
        appointment.complete();
        notifyListeners(AppointmentEvent.COMPLETED, appointment);
    }


    /** Returns a deep copy, so the caller can change it without touching the stored appointment. */
    public Appointment copyOf(int id) {
        return getOrThrow(id).clone();
    }


    /** Removes all cancelled appointments for good, and returns how many were removed. */
    public int purgeCancelled() {
        return appointments.removeIf(a -> a.getStatus() == AppointmentStatus.CANCELLED);
    }


    // ---------- Queries ----------


    /** In the order the appointments were booked. */
    public List<Appointment> listAll() {
        return appointments.findAll();
    }


    /** In natural order: by date and time, then by id (see Appointment.compareTo). */
    public List<Appointment> listByTime() {
        List<Appointment> list = appointments.findAll();
        Collections.sort(list);
        return list;
    }


    public List<Appointment> forPatient(int patientId) {
        return appointments.findAll(a -> a.getPatient().getId() == patientId);
    }


    /** Stream analytics: how many appointments each doctor has, keyed by doctor name. */
    public Map<String, Long> appointmentsPerDoctor() {
        return appointments.findAll().stream()
                .collect(Collectors.groupingBy(a -> a.getDoctor().getName(), Collectors.counting()));
    }


    private static boolean isActive(AppointmentStatus status) {
        return status == AppointmentStatus.PENDING || status == AppointmentStatus.CONFIRMED;
    }
}
