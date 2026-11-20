package com.cabinet.cabinet.service;

import com.cabinet.cabinet.model.DoctorSchedulePeriod;
import com.cabinet.cabinet.model.DoctorUnavailability;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class DoctorScheduleServiceTest {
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
