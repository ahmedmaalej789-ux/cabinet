package com.cabinet.cabinet.service;

import com.cabinet.cabinet.model.AppointmentRecommendation;
import com.cabinet.cabinet.model.DoctorSchedulePeriod;
import com.cabinet.cabinet.model.DoctorUnavailability;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.RendezVous;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AppointmentOptimizationEngineTest {
    private static final String DOCTOR_ID = "MED-1";
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);
    private static final LocalDate TUESDAY = MONDAY.plusDays(1);
    private static final LocalDateTime NOW = MONDAY.atTime(7, 0);

    private final AppointmentOptimizationEngine engine =
            new AppointmentOptimizationEngine();
    private final Medecin doctor =
            new Medecin(DOCTOR_ID, "Durand", "Alice", "Cardiologie", "555");

    @Test
    void suggestsMoveFromOverloadedDayToAvailableDay() {
        List<AppointmentRecommendation> suggestions = analyze(
                List.of(appointment(1, MONDAY, 9), appointment(2, MONDAY, 10)),
                schedules(workPeriod(MONDAY, 8, 12), workPeriod(TUESDAY, 8, 12)),
                Map.of());

        assertEquals(1, suggestions.size());
        assertEquals("Patient 2", suggestions.getFirst().patientName());
        assertEquals(TUESDAY, suggestions.getFirst().proposedTime().toLocalDate());
        assertEquals(2, suggestions.getFirst().estimatedLoadImprovement());
    }

    @Test
    void honorsWeekdaySpecificBreaksAndDoesNotApplyAnotherDaysBreak() {
        List<AppointmentRecommendation> suggestions = analyze(
                List.of(appointment(1, MONDAY, 9), appointment(2, MONDAY, 10)),
                schedules(workPeriod(MONDAY, 8, 12),
                        workPeriod(TUESDAY, 8, 12),
                        breakPeriod(MONDAY, LocalTime.of(9, 30), LocalTime.of(10, 30))),
                Map.of());

        assertEquals(TUESDAY.atTime(10, 0), suggestions.getFirst().proposedTime());
    }

    @Test
    void alignsSlotsToHalfHourGridWithinConfiguredWorkingHours() {
        DoctorSchedulePeriod tuesdayWork = new DoctorSchedulePeriod(
                0, DOCTOR_ID, TUESDAY.getDayOfWeek().getValue(),
                LocalTime.of(8, 15), LocalTime.of(10, 15),
                DoctorSchedulePeriod.PeriodType.WORK);
        List<AppointmentRecommendation> suggestions = analyze(
                List.of(appointment(1, MONDAY, 9), appointment(2, MONDAY, 10)),
                schedules(workPeriod(MONDAY, 8, 12), tuesdayWork),
                Map.of());

        assertEquals(TUESDAY.atTime(9, 30), suggestions.getFirst().proposedTime());
    }

    @Test
    void usesAnotherHalfHourSlotWhenThePreferredSlotConflicts() {
        List<AppointmentRecommendation> suggestions = analyze(
                List.of(appointment(1, MONDAY, 9), appointment(2, MONDAY, 10),
                        appointment(3, MONDAY, 11), appointment(4, TUESDAY, 11)),
                schedules(workPeriod(MONDAY, 8, 12), workPeriod(TUESDAY, 8, 12)),
                Map.of());

        assertEquals(1, suggestions.size());
        assertEquals(TUESDAY.atTime(10, 30), suggestions.getFirst().proposedTime());
    }

    @Test
    void doesNotSuggestDuringDateSpecificUnavailability() {
        DoctorUnavailability unavailable = new DoctorUnavailability(
                1, DOCTOR_ID, TUESDAY, LocalTime.of(8, 0), LocalTime.of(12, 0),
                DoctorUnavailability.Kind.DAY_OFF, "Congé");
        List<AppointmentRecommendation> suggestions = analyze(
                List.of(appointment(1, MONDAY, 9), appointment(2, MONDAY, 10)),
                schedules(workPeriod(MONDAY, 8, 12), workPeriod(TUESDAY, 8, 12)),
                Map.of(AppointmentOptimizationEngine.unavailabilityKey(DOCTOR_ID, TUESDAY),
                        List.of(unavailable)));

        assertTrue(suggestions.isEmpty(), suggestions.toString());
    }

    @Test
    void emptyAppointmentsProduceNoRecommendations() {
        assertTrue(analyze(List.of(), Map.of(), Map.of()).isEmpty());
    }

    private List<AppointmentRecommendation> analyze(
            List<RendezVous> appointments,
            Map<String, List<DoctorSchedulePeriod>> schedules,
            Map<String, List<DoctorUnavailability>> unavailable) {
        return engine.analyze(appointments, List.of(doctor), schedules, unavailable,
                MONDAY, TUESDAY, NOW);
    }

    private Map<String, List<DoctorSchedulePeriod>> schedules(
            DoctorSchedulePeriod... periods) {
        return Map.of(DOCTOR_ID, List.of(periods));
    }

    private DoctorSchedulePeriod workPeriod(
            LocalDate day, int startHour, int endHour) {
        return new DoctorSchedulePeriod(0, DOCTOR_ID, day.getDayOfWeek().getValue(),
                LocalTime.of(startHour, 0), LocalTime.of(endHour, 0),
                DoctorSchedulePeriod.PeriodType.WORK);
    }

    private DoctorSchedulePeriod breakPeriod(
            LocalDate day, LocalTime start, LocalTime end) {
        return new DoctorSchedulePeriod(0, DOCTOR_ID, day.getDayOfWeek().getValue(),
                start, end,
                DoctorSchedulePeriod.PeriodType.BREAK);
    }

    private RendezVous appointment(int id, LocalDate day, int hour) {
        return new RendezVous(id, DOCTOR_ID, "Patient " + id,
                day.atTime(hour, 0), "Planifié", "Dr Alice Durand",
                "Cardiologie", "Patient " + id);
    }
}
