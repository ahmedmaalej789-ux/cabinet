package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DoctorScheduleDAO;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.DoctorSchedulePeriod;
import com.cabinet.cabinet.model.DoctorUnavailability;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DoctorScheduleServiceTest {
    @Test
    void missingWorkScheduleAllowsAppointmentsAtAnyTime() throws Exception {
        DoctorScheduleService service = serviceWith(List.of(), List.of(), false);

        assertDoesNotThrow(() -> service.validateAppointment(
                "MED-1", LocalDateTime.of(2026, 11, 30, 2, 30), 0));
    }

    @Test
    void missingWorkScheduleStillRejectsAppointmentConflicts() {
        DoctorScheduleService service = serviceWith(List.of(), List.of(), true);

        assertThrows(IllegalArgumentException.class, () -> service.validateAppointment(
                "MED-1", LocalDateTime.of(2026, 11, 30, 2, 30), 0));
    }

    @Test
    void missingWorkScheduleStillRejectsBreaksAndUnavailability() {
        DoctorSchedulePeriod breakPeriod = new DoctorSchedulePeriod(
                1, "MED-1", 1, LocalTime.of(2, 0), LocalTime.of(3, 0),
                DoctorSchedulePeriod.PeriodType.BREAK);
        DoctorScheduleService breakService =
                serviceWith(List.of(breakPeriod), List.of(), false);
        assertThrows(IllegalArgumentException.class, () -> breakService.validateAppointment(
                "MED-1", LocalDateTime.of(2026, 11, 30, 2, 30), 0));

        DoctorUnavailability unavailable = new DoctorUnavailability(
                1, "MED-1", LocalDate.of(2026, 11, 30),
                LocalTime.of(2, 0), LocalTime.of(3, 0),
                DoctorUnavailability.Kind.TEMPORARY, "Indisponible");
        DoctorScheduleService unavailableService =
                serviceWith(List.of(), List.of(unavailable), false);
        assertThrows(IllegalArgumentException.class,
                () -> unavailableService.validateAppointment(
                        "MED-1", LocalDateTime.of(2026, 11, 30, 2, 30), 0));
    }

    private DoctorScheduleService serviceWith(
            List<DoctorSchedulePeriod> periods,
            List<DoctorUnavailability> unavailability,
            boolean overlappingAppointment) {
        DoctorScheduleDAO scheduleDao = new DoctorScheduleDAO() {
            @Override
            public List<DoctorSchedulePeriod> findPeriods(String doctorId, int dayOfWeek) {
                return periods;
            }

            @Override
            public List<DoctorUnavailability> findUnavailability(
                    String doctorId, LocalDate date) {
                return unavailability;
            }
        };
        RendezVousDAO appointmentDao = new RendezVousDAO() {
            @Override
            public boolean hasOverlappingAppointment(
                    String doctorId, LocalDateTime start, LocalDateTime end, int excludeId) {
                return overlappingAppointment;
            }
        };
        return new DoctorScheduleService(scheduleDao, appointmentDao);
    }

    @Test
    void backToBackPeriodsDoNotOverlap() {
        DoctorSchedulePeriod breakPeriod = new DoctorSchedulePeriod(
                1, "MED-1", 1,
                LocalTime.of(12, 0), LocalTime.of(13, 0),
                DoctorSchedulePeriod.PeriodType.BREAK);

        assertFalse(breakPeriod.overlaps(
                LocalTime.of(11, 30), LocalTime.of(12, 0)));
        assertTrue(breakPeriod.overlaps(
                LocalTime.of(12, 0), LocalTime.of(12, 30)));
    }

    @Test
    void partialUnavailabilityOverlapsAppointments() {
        DoctorUnavailability unavailable = new DoctorUnavailability(
                1, "MED-1", LocalDate.of(2026, 11, 20),
                LocalTime.of(14, 0), LocalTime.of(15, 0),
                DoctorUnavailability.Kind.TEMPORARY, "Réunion");

        assertTrue(unavailable.overlaps(
                LocalTime.of(14, 15), LocalTime.of(14, 45)));
        assertFalse(unavailable.overlaps(
                LocalTime.of(15, 0), LocalTime.of(15, 30)));
    }

    @Test
    void workingPeriodsRequireFullAppointmentContainment() {
        DoctorSchedulePeriod morning = new DoctorSchedulePeriod(
                1, "MED-1", 1,
                LocalTime.of(8, 0), LocalTime.of(12, 0),
                DoctorSchedulePeriod.PeriodType.WORK);

        assertTrue(!LocalTime.of(11, 30).isBefore(morning.startTime())
                && !LocalTime.of(12, 0).isAfter(morning.endTime()));
        assertFalse(!LocalTime.of(11, 45).isBefore(morning.startTime())
                && !LocalTime.of(12, 15).isAfter(morning.endTime()));
    }

    @Test
    void appointmentDurationIsThirtyMinutes() {
        assertEquals(java.time.Duration.ofMinutes(30),
                DoctorScheduleService.APPOINTMENT_DURATION);
    }
}
