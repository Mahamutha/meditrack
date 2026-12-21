package com.airtribe.meditrack.service;


import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.Validator;


import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


/**
 * Rule-based assistant. There is no machine learning here: fixed keyword rules
 * suggest a specialization, and a simple scan finds free appointment slots.
 * Results are suggestions only and are not medical advice.
 *
 * <p>Nothing in this class reads the clock. Callers pass the "from" time, so results are repeatable.
 */
public final class AIHelper {


    private static final Map<Specialization, List<String>> KEYWORDS = new EnumMap<>(Specialization.class);


    static {
        KEYWORDS.put(Specialization.CARDIOLOGY, List.of(
                "chest pain", "palpitation", "heart", "blood pressure", "hypertension",
                "shortness of breath", "breathless", "cardiac"));
        KEYWORDS.put(Specialization.DERMATOLOGY, List.of(
                "rash", "skin", "itch", "itchy", "acne", "pimple", "eczema", "hives", "dandruff", "hair loss"));
        KEYWORDS.put(Specialization.PEDIATRICS, List.of(
                "child", "children", "baby", "infant", "toddler", "newborn", "kid", "vaccination"));
        KEYWORDS.put(Specialization.ORTHOPEDICS, List.of(
                "bone", "fracture", "joint", "knee", "back pain", "neck pain", "shoulder", "sprain", "ankle", "hip"));
        KEYWORDS.put(Specialization.GENERAL_PHYSICIAN, List.of(
                "fever", "cold", "cough", "headache", "fatigue", "tired", "sore throat",
                "stomach", "nausea", "vomiting", "flu"));
    }


    private AIHelper() {
    }


    // ---------- Doctor recommendation ----------


    /**
     * Returns specializations ranked by how many keywords the text contains. On a tie, a specialist
     * comes before the General Physician. General Physician is always in the list, as the last fallback.
     */
    public static List<Specialization> recommendSpecializations(String symptoms) {
        String text = normalize(Validator.requireNotBlank(symptoms, "symptoms"));


        Map<Specialization, Integer> scores = new EnumMap<>(Specialization.class);
        for (Map.Entry<Specialization, List<String>> entry : KEYWORDS.entrySet()) {
            int hits = 0;
            for (String keyword : entry.getValue()) {
                if (containsWord(text, keyword)) {
                    hits++;
                }
            }
            if (hits > 0) {
                scores.put(entry.getKey(), hits);
            }
        }


        List<Specialization> ranked = scores.keySet().stream()
                .sorted(Comparator
                        .comparing((Specialization s) -> scores.get(s)).reversed()
                        .thenComparing(s -> s == Specialization.GENERAL_PHYSICIAN)
                        .thenComparing(Specialization::ordinal))
                .collect(Collectors.toCollection(ArrayList::new));
        if (!ranked.contains(Specialization.GENERAL_PHYSICIAN)) {
            ranked.add(Specialization.GENERAL_PHYSICIAN);
        }
        return ranked;
    }


    /** Doctors in ranked-specialization order. Within one specialization, the lower fee comes first. */
    public static List<Doctor> recommendDoctors(String symptoms, List<Doctor> doctors) {
        List<Doctor> result = new ArrayList<>();
        for (Specialization specialization : recommendSpecializations(symptoms)) {
            doctors.stream()
                    .filter(d -> d.getSpecialization() == specialization)
                    .sorted(Comparator.comparingDouble(Doctor::getConsultationFee))
                    .forEach(result::add);
        }
        return result;
    }


    /** Lower-case, letters only, single spaces, padded with a space on both sides. */
    private static String normalize(String text) {
        String letters = text.toLowerCase().replaceAll("[^a-z]+", " ").trim();
        return " " + letters + " ";
    }


    /** Whole-word match, also accepting a plural ("rash" matches "rashes"). "rash" does not match "crash". */
    private static boolean containsWord(String paddedText, String keyword) {
        return paddedText.contains(" " + keyword + " ")
                || paddedText.contains(" " + keyword + "s ")
                || paddedText.contains(" " + keyword + "es ");
    }


    // ---------- Slot suggestion ----------


    /**
     * Suggests up to {@code count} free slots for one doctor.
     *
     * @param doctorAppointments appointments of this doctor only. Cancelled ones are ignored
     * @param from               the earliest time to consider
     * @param count              how many slots to return, from 1 to {@code Constants.MAX_SLOT_SUGGESTIONS}
     */
    public static List<LocalDateTime> suggestSlots(List<Appointment> doctorAppointments,
                                                   LocalDateTime from, int count) {
        if (count < 1 || count > Constants.MAX_SLOT_SUGGESTIONS) {
            throw new InvalidDataException("count must be between 1 and " + Constants.MAX_SLOT_SUGGESTIONS);
        }
        Validator.requireNonNull(from, "from");


        List<LocalDateTime> busy = new ArrayList<>();
        for (Appointment a : doctorAppointments) {
            if (a.getStatus() == AppointmentStatus.PENDING || a.getStatus() == AppointmentStatus.CONFIRMED) {
                busy.add(a.getDateTime());
            }
        }


        LocalDateTime earliest = roundUpToSlot(from);
        List<LocalDateTime> slots = new ArrayList<>();
        LocalDate day = earliest.toLocalDate();
        for (int d = 0; d <= Constants.SLOT_SEARCH_DAYS && slots.size() < count; d++, day = day.plusDays(1)) {
            if (!Constants.WORKING_DAYS.contains(day.getDayOfWeek())) {
                continue;
            }
            LocalDateTime slot = day.atTime(LocalTime.of(Constants.CLINIC_START_HOUR, 0));
            LocalDateTime lastStart = day.atTime(LocalTime.of(Constants.CLINIC_END_HOUR, 0))
                    .minusMinutes(Constants.SLOT_MINUTES);
            while (!slot.isAfter(lastStart) && slots.size() < count) {
                if (!slot.isBefore(earliest) && !isBusy(slot, busy)) {
                    slots.add(slot);
                }
                slot = slot.plusMinutes(Constants.SLOT_MINUTES);
            }
        }
        return slots;
    }


    private static boolean isBusy(LocalDateTime slot, List<LocalDateTime> busy) {
        return busy.stream().anyMatch(b -> DateUtil.overlaps(b, slot, Constants.SLOT_MINUTES));
    }


    /** Rounds up to the next multiple of SLOT_MINUTES since midnight. A time already on a slot stays. */
    private static LocalDateTime roundUpToSlot(LocalDateTime time) {
        LocalDateTime t = time.withSecond(0).withNano(0);
        if (t.isBefore(time)) {
            t = t.plusMinutes(1);
        }
        int minutesOfDay = t.getHour() * 60 + t.getMinute();
        int remainder = minutesOfDay % Constants.SLOT_MINUTES;
        return remainder == 0 ? t : t.plusMinutes(Constants.SLOT_MINUTES - remainder);
    }
}
